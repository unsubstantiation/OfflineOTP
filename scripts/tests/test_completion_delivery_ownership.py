"""Unrun structural guards for shared completion ownership and native wakeup adapters."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
PORTABLE = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'
COMPOSE = ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose'


class CompletionDeliveryOwnershipTest(unittest.TestCase):
    def test_common_owner_has_no_native_scheduler_and_transfers_before_effects(self):
        common = (PORTABLE / 'CompletionDeliveryQueue.kt').read_text()
        for forbidden in ('import java.', 'import android.', 'import platform.', 'Runnable', 'Handler', 'EventQueue'):
            self.assertNotIn(forbidden, common)
        delivery = common.split('fun deliver(ticket:', 1)[1].split('fun drainOne()', 1)[0]
        self.assertLess(delivery.index('pending.remove(ticket)'), delivery.index('ticket.deliver()'))
        self.assertIn('if (closed) null else Ticket(', common)
        self.assertIn('pending.toList().also { pending.clear() }', common)
        self.assertIn('it.discard()', common)

    def test_desktop_workers_all_use_recoverable_ui_delivery(self):
        host = (COMPOSE / 'ComposeMain.kt').read_text()
        self.assertNotIn('EventQueue.invokeLater', host)
        self.assertEqual(3, host.count('rememberCompletionDelivery('))
        self.assertIn('completionDelivery.dispatch(deliverRestore, discardRestore)', host)
        self.assertIn('catch (_: Exception) { discardRestore() }', host)
        native = (COMPOSE / 'DesktopCompletionDelivery.kt').read_text()
        self.assertIn('CompletionDeliveryQueue(JvmOperationLock())', native)
        self.assertIn('schedule(Runnable { queue.deliver(ticket) })', native)
        self.assertIn('check(EventQueue.isDispatchThread())', native)
        self.assertIn('while (queue.drainOne())', native)
        self.assertIn('onDispose { delivery.close() }', native)

    def test_native_picker_is_only_an_os_adapter(self):
        native = (COMPOSE / 'DesktopSavePicker.kt').read_text()
        common = (PORTABLE / 'FilePickerPresentation.kt').read_text()
        self.assertEqual(1, native.count('FileDialog(parent,'))
        self.assertIn('FilePickerPresentation.request(purpose, generatedFilename)', native)
        self.assertIn('request.title', native)
        self.assertIn('request.suggestedFilename?.let { native.file = it }', native)
        self.assertNotIn('"Export ', native)
        self.assertNotIn('"Open ', native)
        for purpose in ('EXPORT_ARCHIVE', 'EXPORT_PASSWORDS', 'EXPORT_EMAIL', 'EXPORT_THUNDERBIRD',
                        'OPEN_THUNDERBIRD', 'OPEN_SSHBOSS', 'OPEN_SSHBOSS_KEY', 'OPEN_PREFERENCES',
                        'OPEN_EMAIL', 'OPEN_PASSWORDS', 'OPEN_QR_IMAGE', 'OPEN_ENCRYPTED_BACKUP',
                        'EXPORT_SSHBOSS', 'EXPORT_PREFERENCES', 'EXPORT_ENCRYPTED_BACKUP'):
            self.assertIn('FilePickerPurpose.' + purpose, native)
            self.assertIn('FilePickerPurpose.' + purpose + ' ->', common)

    def test_rekey_native_hosts_do_not_restate_common_gui_password_rules(self):
        desktop = (ROOT / 'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopPasswordChange.kt').read_text()
        android = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivityDialogs.kt').read_text()
        admission = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PasswordChangeSurface.kt').read_text()
        for source in (desktop, android, admission):
            self.assertIn('PortableRekeyInput.validationError(', source)
        self.assertNotIn('current == next', desktop)
        self.assertNotIn('next == current', android)
        self.assertNotIn('hasUnpairedSurrogates', desktop)


    def test_separate_backup_export_input_policy_is_shared_and_callbacks_are_guarded(self):
        controller = (PORTABLE / 'PortableVaultController.kt').read_text()
        desktop = (ROOT / 'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEncryptedExport.kt').read_text()
        apple = (ROOT / 'ios/App/Sources/VaultStore.swift').read_text()
        form = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EncryptedExportDialog.kt').read_text()
        self.assertIn('EncryptedExportInput.validationError(password, draft["backupConfirm"].orEmpty(), strings)', controller)
        self.assertIn('EncryptedExportInput.valid(password, confirmation)', desktop)
        self.assertIn('EncryptedExportInput.shared.validationError(password: password, confirmation: password,', apple)
        self.assertIn('if (!busy && EncryptedExportInput.valid(password, confirmation))', form)
        self.assertIn('if (!busy && EncryptedExportInput.valid(recoveryPassword, recoveryPassword))', form)
        self.assertIn('if (!busy) { clear(); onSnapshot() }', form)


if __name__ == '__main__':
    unittest.main()
