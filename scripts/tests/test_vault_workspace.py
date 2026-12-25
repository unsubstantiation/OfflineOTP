"""Native roots project engine values; common code owns page-versus-vault presentation."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
PACKAGE = 'kotlin/com/fairuniversal/offlineotp/ui/vault'
COMMON = ROOT / 'ui-foundation/src/commonMain' / PACKAGE


class VaultWorkspaceTest(unittest.TestCase):
    def test_common_root_selects_lazily_without_engine_or_platform_authority(self):
        common = (COMMON / 'VaultWorkspace.kt').read_text()
        self.assertIn('if (!navigation.active) return', common)
        self.assertIn('val selected = navigation.page != null', common)
        self.assertIn('if (showPage) page() else vault()', common)
        self.assertIn('vault()', common)
        self.assertIn('val request = navigation.request(page)', common)
        self.assertIn('if (request != null) VaultWorkspacePage(request)', common)
        self.assertIn('SharedFeedbackPage(notice, onDismissNotice)', common)
        self.assertIn('VaultSecondaryPageContent(', common)
        for field in ('body', 'groups', 'onSelectTool', 'onBack', 'words', 'busy', 'locale'):
            self.assertIn(f'{field} = request.{field}', common)
        for forbidden in ('import java.', 'import android.', 'import platform.', 'VaultController', 'VaultActions', 'DesktopVaultState'):
            self.assertNotIn(forbidden, common)
        self.assertIn('val selected = page ?: return null', common)
        self.assertIn('active && epoch == ticket && page == selected', common)
        self.assertIn('val current = request.takeIf { active && epoch == ticket && page == selected }', common)

    def test_desktop_has_only_native_admission_and_common_navigation_projection(self):
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        self.assertIn('val pageNavigation = remember(vault) { VaultPageNavigation() }', desktop)
        self.assertIn('DisposableEffect(pageNavigation) { onDispose { pageNavigation.close() } }', desktop)
        for page in ('SETTINGS', 'BACKUPS'):
            self.assertIn(f'if (lifetime.checkActive() && !vault.isLocked) pageNavigation.open(VaultSecondaryPage.{page})', desktop)
        self.assertIn('VaultWorkspaceContent(', desktop)
        self.assertIn('page = { page, onBack ->', desktop)
        self.assertIn('VaultSecondaryPresentation(', desktop)
        self.assertIn('body = page.body,', desktop)
        self.assertIn('SettingsOverviewProjection.groups(', desktop)
        self.assertIn('BackupOverviewProjection.groups(', desktop)
        for forbidden in ('var secondaryPage', 'if (page != null)', 'VaultSecondaryScreen('):
            self.assertNotIn(forbidden, desktop)
        # The desktop keeps no page model of its own: no row list, no section list, no projection
        # helper in `ui`. The rows it draws are the contract's, and the values are the host's. The
        # One catalogue reference resolves page keys to the tools-bar vocabulary for dispatch and
        # wording — exactly what the phone's backups page does — never a row or section selection.
        self.assertNotIn('PortableToolItem(', desktop)
        self.assertIn('VaultSurfaceCatalogue.toolKey(key)', desktop)
        settings_action = desktop.split('private fun desktopSettingsAction(', 1)[1]
        self.assertIn('VaultSurfaceCatalogue.toolKey(key)', settings_action)
        for duplicated in ('"autoLock" ->', '"passwordChange" ->', '"searchIncludes" ->',
                           '"storageLocation" ->', '"biometricUnlock" ->'):
            self.assertNotIn(duplicated, settings_action)
        self.assertNotIn('VaultSurfaceCatalogue.rows(', desktop)
        self.assertNotIn('VaultSurfaceCatalogue.keys(', desktop)
        self.assertNotIn('VaultPageBody.SETTINGS', desktop)
        self.assertNotIn('VaultPageBody.BACKUPS', desktop)

    def test_desktop_page_projection_keeps_compose_state_outside_the_plain_callback(self):
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        page = desktop.split('page = { page, onBack ->', 1)[1].split('\n        }\n    ) {', 1)[0]
        self.assertNotIn('remember(', page,
                         'the page argument is a plain presentation callback, not a composable lambda')
        lookup = 'val quickUnlockEnrollment = remember(vault.generation) {'
        self.assertIn(lookup, desktop)
        self.assertLess(desktop.index(lookup), desktop.index('VaultWorkspaceContent('))
        cached_lookup = desktop[desktop.index(lookup):desktop.index('VaultWorkspaceContent(')]
        self.assertIn('lazy {', cached_lookup,
                      'showing the vault root must not read the enrollment file eagerly')
        # The one settings snapshot is assembled once, before the workspace, from the cached
        # enrollment lookup; the page lambda only projects it and never reads the lookup itself.
        self.assertIn('val settingsSnapshot = com.fairuniversal.offlineotp.ui.portable.VaultSettingsSnapshot(', desktop)
        self.assertIn('biometricEnabled = if (platformEnrolled || platformAvailable) platformEnrolled else quickUnlockEnrollment.value', desktop)
        self.assertIn('settingsSnapshot,', page)
        self.assertNotIn('quickUnlockEnrollment', page)

    def test_route_and_payload_diagnostics_are_redacted_and_catalogue_based(self):
        common = (COMMON / 'VaultWorkspace.kt').read_text()
        for name in ('VaultSecondaryPresentation', 'VaultPageNavigation'):
            self.assertIn(f'{name}(redacted)', common)
            self.assertNotIn(f'data class {name}', common)
        for page in ('SETTINGS', 'BACKUPS'):
            self.assertIn(f'{page}(com.fairuniversal.offlineotp.ui.portable.VaultRoute.{page})', common)
        self.assertIn('val sections: List<String> get() = body.sections', common)
        self.assertIn('private set', common)
