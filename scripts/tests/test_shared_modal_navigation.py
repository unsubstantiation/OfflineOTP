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
        for route in ('ENROLL', 'REMOVE', 'COPY', 'OATH'):
            self.assertIn('hardwareNavigation.launch(HardwareLaunchRoute.' + route + ')', host)
        self.assertIn('override fun transferActive() = transferNavigation.occupied', host)
        self.assertIn('override fun hardwareActive() = hardwareNavigationHolder[0]?.occupied == true', host)
        self.assertIn('onDispose { hardwareNavigation.close();', host)


if __name__ == '__main__':
    unittest.main()
