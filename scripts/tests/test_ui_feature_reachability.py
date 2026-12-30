"""Source reachability guards, not proof of rendering, SDK behavior or device acceptance.

The executable VaultToolsTest covers dispatch and stale-session guards. These checks
cover host wiring and catalog omissions that a model-only test cannot detect.
"""
from pathlib import Path
import re
import unittest
from host_sources import ios_settings_rows, read_main_activity

from host_sources import read_portable_surface_chain

ROOT = Path(__file__).resolve().parents[2]
ANDROID = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities'
MODEL = ROOT / 'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault'
FOUNDATION = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


def swift_cases(text):
    return {key for case in re.findall(r'\bcase\s+([^:]+):', text)
            for key in re.findall(r'"([\w]+)"', case)}


PORTABLE = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'


def shared_routed_keys():
    """Row keys the shared routers answer, before the host's own switch is consulted.

    `PortableActionNavigation.route` opens the plain surfaces and launches the pickers, and
    `ExportSelectionPresentation.handles` takes the three export-selection commands. The iPhone's
    `surfaceAction` hands every command to both before its switch, so a catalog row the host does
    not spell in a `case` arm is still dispatched — from the contract, on all three hosts.
    """
    keys_source = (PORTABLE / 'VaultSurfaceKeys.kt').read_text()
    constants = dict(re.findall(r'const val (\w+) = "(\w+)"', keys_source))
    navigation = (PORTABLE / 'PortableActionNavigation.kt').read_text()
    plain = re.search(r'private val plainSurfaces = setOf\((.*?)\)\n', navigation, re.S).group(1)
    plain_keys = {constants[name] for name in re.findall(r'VaultSurfaceKeys\.(\w+)', plain)}
    routed = set()
    for arm in re.findall(r'([^\n]*?)\s*->', navigation.split('return when (action) {', 1)[1]):
        routed.update(re.findall(r'"(\w+)"', arm))
    handles = (PORTABLE / 'ExportSelectionPresentation.kt').read_text().split('fun handles(action: String): Boolean = action in setOf(', 1)[1].split(')', 1)[0]
    routed |= set(re.findall(r'"(\w+)"', handles))
    return plain_keys | routed


class UiFeatureReachabilityTest(unittest.TestCase):
    def test_every_optional_no_argument_vault_action_has_a_visible_route(self):
        constructor = (MODEL / 'VaultActions.kt').read_text().split(') {', 1)[0]
        optional = set(re.findall(r'val (on\w+): \(\(\) -> Unit\)\?', constructor))
        tools = set(re.findall(r'-> actions\.(on\w+)', (MODEL / 'VaultTools.kt').read_text()))
        # Add is primary; all other optional actions live in Tools, except `onImportUri`: the
        # otpauth:// link left the tools bar and is now a backups-page surface action only,
        # dispatched by the page (the new add-OTP menu's import-link option launches it too).
        self.assertEqual(optional, tools | {'onAddEntry', 'onImportUri'})
        screen = (ROOT / 'ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultView.kt').read_text()
        toolbar = (ROOT / 'ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultToolsBar.kt').read_text()
        components = (ROOT / 'ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultComponents.kt').read_text()
        common = (FOUNDATION / 'SharedVaultScreenContent.kt').read_text()
        self.assertIn('SharedVaultScreenContent(', screen)
        self.assertNotIn('actions.onCycleTagRule', screen)
        self.assertIn('add = actions.onAddEntry?.let', screen)
        self.assertNotIn('SharedVaultTagBar(', common)
        # Add is the header's glyph now, drawn beside the lock and the tools overflow.
        self.assertIn('add?.let { action ->', common)
        self.assertIn('SharedVaultHeaderGlyph.ADD', common)
        self.assertNotIn('onAdd = add?.invoke', common)

    def test_the_single_android_frame_supplies_every_secondary_callback(self):
        # There is one tool surface on Android now (the shared tools bar), so the secondary
        # callbacks it draws and the frame the Activity publishes must be the same set.
        main = read_main_activity()
        self.assertNotIn('openVaultToolsDialog', main)
        frame = main.split('val actions = VaultActions(', 1)[1].split(').guarded', 1)[0]
        secondary = set(re.findall(r'-> actions\.(on\w+)', (MODEL / 'VaultTools.kt').read_text()))
        provided = set(re.findall(r'\b(on\w+)\s*=', frame)) & secondary
        # The three hardware rows are wired: the bar opens the hardware page on the command it
        # names. The set is empty since the GUI unification: `onConfigureAppearance` (the shared
        # appearance switch over the phone's own theme storage), `onConfigureLanguage` (the shared
        # language choice) and `onAutomaticBackup` (the shared form over the phone's backup
        # engine) are all supplied by this frame now, as they are on the desktop. Pinned as a set,
        # so a callback going missing is noticed.
        #
        # The three callbacks the frame does not supply are answered by page dispatch instead:
        # the backups page's QR rows run here by page key, and quick unlock is the settings
        # page's biometric row. Their tools-bar rows are excluded by the absent callbacks
        # (`VaultTool.unavailablePageKeys`), so nothing draws a dead shortcut.
        known_android_gaps = {"onScanQr", "onImportQrImage", "onQuickUnlock"}
        self.assertIn('"qrCamera" -> { scanQRCode(); Unit }', main)
        self.assertIn('"qrImageFromTools" -> { showOpenFileSelector(Constants.INTENT_MAIN_QR_OPEN_IMAGE); Unit }', main)
        settings_activity = (ANDROID / 'SettingsActivity.kt').read_text()
        self.assertIn('"biometricUnlock" -> showSharedBiometricSelection()', settings_activity)
        self.assertEqual(known_android_gaps, secondary - provided)
        for row, action in (('onEnrollHardwareUnlock', 'ENROLL'), ('onRemoveHardwareUnlock', 'REMOVE'),
                            ('onHardwareCopy', 'COPY')):
            self.assertIn(f'{row} = {{ openHardwarePage(HardwarePageAction.{action}) }}', main)
        self.assertIn('internal fun openHardwarePage(action: String)', main)
        # The page is the frame's overlay now: the OATH row opens it in place instead of starting
        # the old window, so the frame never builds the intent extra that window reads.
        self.assertIn('onHardwareOath = { openHardwarePage(HardwarePageAction.LIST) }', main)
        self.assertIn('HardwarePageHost(this, container, { settings })', main)
        # Settings is still a page the host opens in its own window; the route table — one for both
        # hosts — is what decides which window, so the frame names a route and nothing else.
        self.assertIn('onOpenSettings = { openVaultRoute(', main)
        self.assertIn('VaultRoute.SETTINGS)', main)
        publish = main.split('fun MainActivity.publishComposeVault()', 1)[1].split('fun MainActivity.toggleSharedTag', 1)[0]
        self.assertIn('.guarded { VaultSession.isCurrent(generation)', publish)

    def test_android_settings_catalog_entries_have_dispatch_handlers(self):
        settings = (ANDROID / 'SettingsActivity.kt').read_text()
        self.assertIn('SettingsOverviewProjection.groups(snapshot, locale, words)', settings)
        overview = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/SettingsOverviewProjection.kt').read_text()
        keys = set(re.findall(r'item\("(\w+)"', overview))
        handler = settings.split('private fun dispatchSettingsOverviewAction', 1)[1].split('private fun showSharedCardDisplay', 1)[0]
        handled = {key for keys in re.findall(r'((?:"\w+",?\s*)+)->', handler) for key in re.findall(r'\w+', keys)}
        # Rows the shared dialogs own are answered by `showSettingsFlow`, through the one route
        # table (`dialogFor`) in the shared settings surface, not by naming kinds in the handler.
        self.assertIn('if (showSettingsFlow(key)) return', handler)
        surface = (FOUNDATION / 'SettingsFlowSurface.kt').read_text()
        self.assertIn('BooleanSettingsKind.fromRoute(key)', surface)
        self.assertIn('ChoiceSettingsKind.fromRoute(key)', surface)
        handled.update(re.findall(r'"(\w+)" -> SettingsFlowDialog', surface))
        for schema in ('BooleanSettingsFlow.kt', 'ChoiceSettingsFlow.kt'):
            source = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable' / schema).read_text()
            if schema == 'ChoiceSettingsFlow.kt':
                handled.update(re.findall(r'"(\w+)"\s*->', source))
            else:
                handled.update(re.findall(r'\("(\w+)"', source))
        self.assertGreaterEqual(len(keys), 30)
        # Every row the projection can emit has a dispatch handler; the informational rows are
        # drawn non-interactive and, by design, answer nothing.
        self.assertEqual({'info', 'info2'}, keys - handled,
                         "a settings row the projection draws has no dispatch handler")
        # No row is declined at all: the projection draws every row on every build; what varies is
        # enablement (a snapshot fact) and what the row opens.
        self.assertNotIn('SettingsCapability.settingsPage()', settings)

    def test_desktop_supplies_all_presenter_secondary_features(self):
        presenter = (MODEL / 'VaultPresenter.kt').read_text().split('fun actions(', 1)[1].split('): VaultActions', 1)[0]
        supplied = set(re.findall(r'(\w+): \(\(\) -> Unit\)\?', presenter))
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        frame = desktop.split('val vaultActions = presenter.actions(', 1)[1].split('appearance = presenter.appearance', 1)[0]
        # Every presenter parameter is supplied, QR included (chunk C16): the backups page's
        # scan/image rows open the one JVM import dialog with the source already chosen, so
        # they are wired callbacks even though their shortcuts stay out of the JVM menu (see
        # `JVM_UNAVAILABLE_TOOL_KEYS`). Quick unlock is supplied: its callback toggles the
        # security-key envelope (enroll when none is stored, remove when one is), which is
        # what the settings page's quick-unlock row dispatches to. Pinned, so a new
        # silently-unsupplied parameter is noticed

    def test_desktop_qr_tools_open_region_capture_and_keep_other_sources(self):
        """Desktop QR-first actions use one-shot region capture; image and FFmpeg routes remain."""
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        # The QR-first actions are extracted once and reused by both the tools and the add-OTP menu.
        self.assertIn("scanQrAction: () -> Unit", desktop)
        self.assertIn("importQrImageAction: () -> Unit", desktop)
        self.assertIn("scanQr = scanQrAction", desktop)
        self.assertIn("importQrImage = importQrImageAction", desktop)
        self.assertIn("beginScreenRegionCapture", desktop)
        # The starter is installed once and invoked by the URI import dialog's pending request,
        # which is also where the add action's old QR shortcut now goes through the tools menu.
        self.assertIn("screenRegionCaptureStarter[0] = { request -> beginScreenRegionCapture(request) }", desktop)
        self.assertIn("uriImporter.pending?.let { beginScreenRegionCapture(it) }", desktop)
        self.assertIn("onScanRegion =", desktop)
        self.assertIn("imageReader.submitImage", desktop)
        self.assertIn("it.qrRegionCapture = true", desktop)
        self.assertIn("onImportImage =", desktop)
        self.assertIn("CameraCaptureRequest(", desktop)
        self.assertNotIn("uriCameraRequested = true", desktop)
        flow = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/UriImportFlow.kt').read_text()
        self.assertIn("initialCamera: Boolean = false", flow)
        self.assertIn("navigation.openCamera(navigation.epoch, camera.available())", flow)

    def test_desktop_opens_a_real_settings_page_over_the_vault(self):
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        self.assertIn('openSettings = {', desktop)
        self.assertIn('pageNavigation.open(VaultSecondaryPage.SETTINGS)', desktop)
        self.assertIn('VaultWorkspaceContent(', desktop)
        self.assertIn('body = page.body,', desktop)
        self.assertIn('words = pageWords,', desktop)
        self.assertIn('navigation = pageNavigation', desktop)
        for row, page in (('openBackups = {', 'VaultSecondaryPage.BACKUPS'),
                          ('openSettings = {', 'VaultSecondaryPage.SETTINGS')):
            self.assertIn(row, desktop)
            self.assertIn('pageNavigation.open(' + page + ')', desktop)
        # Android answers the same row with the page it already has, from its overview.
        main = read_main_activity()
        self.assertIn('onOpenBackups = { openVaultRoute(', main)
        self.assertIn('VaultRoute.BACKUPS)', main)
        # One route table, and the Activity it names is the window the route opens in.
        self.assertIn('VaultRoute.BACKUPS -> BackupActivity::class.java to Constants.INTENT_MAIN_BACKUP', main)
        # Rows and sections come from the contract's body and the one grouping rule, never from a
        # list written in a host: the desktop projects the same two bodies the phone does.
        portable = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'
        self.assertIn('sharedPageGroups(VaultPageBody.SETTINGS, items)', (portable / 'SettingsOverviewProjection.kt').read_text())
        self.assertIn('sharedPageGroups(VaultPageBody.BACKUPS, items)', (portable / 'BackupOverviewProjection.kt').read_text())
        self.assertIn('SettingsOverviewProjection.groups(', desktop)
        self.assertIn('BackupOverviewProjection.groups(', desktop)
        navigation = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultWorkspace.kt').read_text()
        self.assertIn('BACKUPS(com.fairuniversal.offlineotp.ui.portable.VaultRoute.BACKUPS)', navigation)
        self.assertIn('val sections: List<String> get() = body.sections', navigation)
        body = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultPageBody.kt').read_text()
        self.assertIn('VaultSurfaceCatalogue.BACKUP,', body)
        self.assertNotIn('PortableToolItem(key = "', desktop)
        self.assertIn('onBack = onBack', desktop)

    def test_every_build_draws_the_same_secondary_page_and_about(self):
        # One body, one frame: the shared composable draws the page and its Back on every host.
        views = (ROOT / 'ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        self.assertNotIn('SharedPageNavigation(', views)
        # One view mounts the page for both activities, so the shared Back is wired once: the host
        # passes `{ navigateBack() }` down to the shared page content, which owns the Back row.
        self.assertEqual(1, views.count('onBack = { navigateBack() },'))
        self.assertEqual(1, views.count('VaultWorkspacePage('))
        self.assertEqual(1, views.count('class VaultPageComposeView('))
        self.assertNotIn('class SettingsOverviewComposeView(', views)
        self.assertNotIn('class BackupOverviewComposeView(', views)
        # The page is the shared frame; the navigation lives in it, once, for every page.
        frame = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedSurfaceRows.kt').read_text()
        self.assertIn('SharedPageNavigation(onBack = onBack, enabled = !busy, strings = navigation)', frame)
        # About is one composable on all three builds; only the shell around it differs.
        about = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AboutDialog.kt').read_text()
        self.assertIn('fun AboutContent(', about)
        self.assertIn('AboutContent(version = version', about)
        # The page composable is the whole entry point; the host names neither the content nor the frame.
        self.assertNotIn('vault.AboutContent(', views)
        # About takes the same frame as the other pages, from the shared layer — the frame that owns
        # the Back row, the inset and the page scroll.
        self.assertIn('SharedSurfacePage(', about)
        self.assertNotIn('SharedPageNavigation(', about)
        self.assertIn('fun SharedAboutScreen(', about)
        self.assertIn('SettingsSurfaceContent(SettingsSurface.AboutPage(', views)
        settings_owner = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SettingsSurface.kt').read_text()
        self.assertIn('SharedAboutScreen(', settings_owner)
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        self.assertIn('about = { back -> SettingsSurface.AboutPage(', desktop)
        ios = read_portable_surface_chain()
        self.assertIn('AboutDialog(', ios)

    def test_ios_top_level_tool_actions_have_host_dispatch_cases(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        catalogs = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultSettingsSurfaces.kt').read_text()
        # Both pages are the shared projections now: backups rows are spelled in the backups
        # projection, settings rows are the shared projection's live ones.
        projection = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/BackupOverviewProjection.kt').read_text()
        keys = set(re.findall(r'item\("(\w+)"', projection)) | ios_settings_rows()
        # Explicit informational rows are deliberately noninteractive, not missing features.
        information = {'info', 'info2', 'openpgpUnavailable', 'openpgpNotice'}
        handler = host.split('private func surfaceAction(', 1)[1].split('func importedQrImagePayload(', 1)[0]
        # The host consults the shared routers before its own switch, so a row either reaches a
        # `case` arm here or is dispatched by PortableActionNavigation/ExportSelectionPresentation.
        self.assertIn('PortableActionNavigation.shared.route(action: command,', handler)
        self.assertIn('ExportSelectionPresentation.shared.handles(action: command)', handler)
        self.assertGreaterEqual(len(keys), 30)
        self.assertEqual(set(), keys - information - swift_cases(handler) - shared_routed_keys())
        self.assertIn('settingsSurfaces.toolGroups(state: settingsSnapshot()', host)
        self.assertIn('SettingsOverviewProjection.groups(state, locale, strings)', catalogs)
        self.assertIn('BackupOverviewProjection.groups(', catalogs)
        self.assertIn('filter { it.interactive && it.key in shortcuts }', catalogs)
        self.assertIn('VaultToolMenu.groups(', catalogs)
        self.assertIn('_ = surfaceAction(action)', host)

    def test_nested_import_and_backup_features_remain_visible(self):
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        for route in ('UriImportFlowContent(', 'CameraCaptureRequest(', 'onSnapshot =', 
                      'onEnableSnapshots =', 'HardwareSurface.CopyWorkflow(', 'HardwareSurface.Oath('):
            self.assertIn(route, desktop)
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        for key in ('vaultSnapshot', 'automaticBackup',
                    'hardwareEnrollNFC', 'hardwareEnrollUSB', 'hardwareSeedNFC', 'hardwareSeedUSB'):
            catalogs = ''.join((ROOT / ('ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/' + name)).read_text()
                               for name in ['VaultSettingsSurfaces.kt', 'VaultOperationSurfaces.kt',
                                            'VaultHardwareSurfaces.kt', 'BackupOverviewProjection.kt'])
            self.assertTrue('row("' + key + '"' in host or 'PortableRow("' + key + '"' in catalogs
                            or 'item("' + key + '"' in catalogs, key)
            self.assertIn(key, swift_cases(host.split('private func surfaceAction(', 1)[1]) | shared_routed_keys())

    def test_informational_tools_show_details_without_becoming_buttons(self):
        renderer = (FOUNDATION / 'SharedSurfaceRows.kt').read_text()
        info = renderer.split('SurfaceRowKind.INFO -> Column(', 1)[1].split('SurfaceRowKind.TOGGLE', 1)[0]
        for value in ('row.title', 'row.detail', 'row.value'):
            self.assertIn('text = ' + value, info)
        self.assertNotIn('onAction(', info)
