"""Native controllers supply capabilities, not independent form-replacement/transfer sequences."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'
DESKTOP = ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt'


class SharedModalNavigationTest(unittest.TestCase):
    def test_entry_and_settings_replacement_is_common(self):
        host = DESKTOP.read_text()
        for kind in ('CREATE', 'EDIT', 'DETAILS', 'COPY', 'ACTIONS', 'CONFIRM', 'AUTO_LOCK', 'LAYOUT', 'SEARCH', 'APPEARANCE'):
            self.assertIn(f'modalNavigation.open(VaultModalKind.{kind})', host)
        self.assertIn('override fun dismiss(kind: VaultModalKind)', host)
        self.assertIn('onDispose { modalNavigation.close() }', host)
        owner = (CONTRACT / 'VaultModalNavigation.kt').read_text()
        self.assertIn('for (kind in VaultModalKind.entries)', owner)
        self.assertIn('kind == target || (retainEditor && kind == VaultModalKind.EDIT)', owner)
        self.assertLess(owner.index('port.dismiss(kind)'), owner.index('show()'))
        self.assertIn('port.generation() == generation', owner)
        self.assertIn('closed || replacing', owner)

    def test_android_activity_prompts_use_the_same_replacement_owner(self):
        """The phone had one owner per prompt slot; the desktop had one owner per app."""
        dialogs = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivityDialogs.kt').read_text()
        activity = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt').read_text()
        vault_view = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivityVaultView.kt').read_text()
        for kind in ('STORAGE', 'LAYOUT', 'SEARCH', 'AUTO_LOCK', 'APPEARANCE', 'LANGUAGE', 'BACKUP'):
            self.assertIn(f'vaultModalNavigation.open(VaultModalKind.{kind})', dialogs)
        self.assertIn('override fun dismiss(kind: VaultModalKind)', activity)
        self.assertIn('internal fun MainActivity.dismissModal(kind: VaultModalKind)', dialogs)
        # Kinds the vault controller owns are forwarded, not dismissed twice.
        self.assertIn('else -> adapter?.dismissModal(kind)', dialogs)
        # Workers and the hardware page stay out of ephemeral form cleanup on both hosts.
        self.assertIn('VaultModalKind.TRANSFER,', dialogs)
        self.assertIn('VaultModalKind.HARDWARE -> Unit', dialogs)
        # An editor the vault raises retires the Activity's settings prompts in the other direction.
        self.assertIn('controller.retireActivityPrompts = { retireSettingsPrompts() }', vault_view)
        controller = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt').read_text()
        self.assertIn('internal var retireActivityPrompts: (() -> Unit)? = null', controller)
        self.assertIn('override fun dismiss(kind: VaultModalKind) = dismissModal(kind)', controller)
        self.assertIn('internal fun dismissModal(kind: VaultModalKind)', controller)
        # The catalogue is one list for every build, not one list per build.
        self.assertIn('HARDWARE, STORAGE, LANGUAGE, BACKUP', (CONTRACT / 'VaultModalNavigation.kt').read_text())

    def test_android_settings_prompts_ride_the_same_owner(self):
        """The settings screen's slot scaffold was the last bespoke one on Android."""
        settings = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt').read_text()
        self.assertIn('private val settingsModalNavigation = VaultModalNavigation(', settings)
        self.assertIn('override fun dismiss(kind: VaultModalKind)', settings)
        scaffold = settings.split('private fun <T : ComposeDialogHost> showTrackedSettingsPrompt(', 1)[1] \
            .split('internal fun showSettingsNotice(', 1)[0]
        self.assertIn('settingsModalNavigation.open(kind) {', scaffold)
        self.assertIn('kind: VaultModalKind = VaultModalKind.SETTINGS_FLOW', scaffold)
        # Dismissing the visible prompt must not end the owner: the screen dismisses and reopens.
        dismiss = settings.split('internal fun dismissSettingsPrompts() {', 1)[1].split('\n    }', 1)[0]
        self.assertNotIn('settingsModalNavigation.close()', dismiss)
        destroy = settings.split('override fun onDestroy() {', 1)[1].split('\n    }', 1)[0]
        self.assertIn('settingsModalNavigation.close()', destroy)
        # The settings flows the screen owns are one catalogue kind, mapped on both hosts.
        self.assertIn('SETTINGS_FLOW', (CONTRACT / 'VaultModalNavigation.kt').read_text())
        self.assertIn('VaultModalKind.SETTINGS_FLOW ->', DESKTOP.read_text())

    def test_all_desktop_transfer_entry_points_use_common_launch_admission(self):
        host = DESKTOP.read_text()
        routes = ('BACKUP_EXPORT', 'SSHBOSS_EXPORT', 'RESTORE', 'URI_IMPORT', 'PASSWORD_IMPORT',
                  'EMAIL_IMPORT', 'THUNDERBIRD_IMPORT', 'SSHBOSS_IMPORT', 'ARCHIVE_EXPORT',
                  'PASSWORD_EXPORT', 'EMAIL_EXPORT', 'THUNDERBIRD_EXPORT', 'PREFERENCES_EXPORT', 'PREFERENCES_IMPORT')
        for route in routes:
            self.assertIn(f'transferNavigation.launch(VaultTransferRoute.{route})', host)
            self.assertIn(f'add(VaultTransferRoute.{route})', host)
        self.assertIn('override fun retireForms() = modalNavigation.open(VaultModalKind.TRANSFER)', host)
        self.assertIn('onDispose { transferNavigation.close() }', host)
        owner = (CONTRACT / 'VaultTransferNavigation.kt').read_text()
        self.assertIn('closed || launching', owner)
        self.assertIn('port.activeRoutes()', owner)
        self.assertLess(owner.index('port.retireForms()'), owner.index('open()'))
        self.assertIn('port.generation() == generation', owner)
        # Native file/session checks after nested-event-loop pickers must remain, too.
        self.assertIn('selectFile(FilePickerPurpose.OPEN_ENCRYPTED_BACKUP,', host)
        self.assertIn('override fun authorized() = lifetime.checkActive() && !vault.isLocked', host)
        self.assertIn('override fun generation() = vault.generation', host)
        self.assertIn('selectFile(FilePickerPurpose.EXPORT_ENCRYPTED_BACKUP,', host)

    def test_editor_overlay_and_hardware_launch_rules_are_common(self):
        host = DESKTOP.read_text()
        editor = host.split('val editRequest = editing.pending', 1)[1].split('entryActions.pending?.let { actionRequest', 1)[0]
        for action in ('DETAILS', 'QR', 'DELETE'):
            self.assertIn('EntryEditorAction.' + action, editor)
        self.assertIn('modalNavigation.fromEditor(', editor)
        self.assertIn('isCurrent = { editing.pending === editRequest }', editor)
        self.assertIn('modalNavigation.dismissEditor { editing.pending === editRequest }', editor)
        self.assertIn('transferNavigation.launch(VaultTransferRoute.ARCHIVE_EXPORT)', editor)
        self.assertNotIn('editing.dismiss(editRequest)', editor)
        for route in ('ENROLL', 'REMOVE', 'COPY', 'OATH', 'PLATFORM_ENROLL', 'PLATFORM_REMOVE'):
            self.assertIn('hardwareNavigation.launch(HardwareLaunchRoute.' + route + ')', host)
        self.assertIn('override fun transferActive() = transferNavigation.occupied', host)
        self.assertIn('override fun hardwareActive() = hardwareNavigationHolder[0]?.occupied == true', host)
        self.assertIn('onDispose { hardwareNavigation.close();', host)


if __name__ == '__main__':
    unittest.main()
