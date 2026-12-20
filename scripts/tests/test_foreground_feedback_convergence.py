"""Feedback ownership guards; native notification delivery/Compose execution require devices."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp'
HOST = ROOT / 'ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host'


class ForegroundFeedbackConvergenceTest(unittest.TestCase):
    def test_no_native_toast_renderer_survives_in_production_sources(self):
        for root in ('app/src/main', 'ui-foundation/src/androidMain', 'ui-foundation/src/commonMain'):
            for path in (ROOT / root).rglob('*.kt'):
                self.assertNotIn('Toast.makeText(', path.read_text(), str(path))

    def test_copy_effect_and_feedback_have_distinct_owners(self):
        tools = (APP / 'Utilities/Tools.kt').read_text()
        effect = tools.split('@JvmStatic fun copyToClipboard', 1)[1]
        self.assertIn('ClipboardLease.of(context).copy(text)', effect)
        self.assertNotIn('Toast', effect)
        controller = (APP / 'View/AndroidVaultController.kt').read_text()
        wrapper = controller.split('private fun copyWithFeedback', 1)[1].split('private fun dismissTransientUi', 1)[0]
        self.assertIn('Tools.copyToClipboard(context, value)', wrapper)
        self.assertIn('showFeedback(R.string.toast_copied_to_clipboard)', wrapper)
        hardware = (APP / 'Activities/HardwareKeyActivity.kt').read_text()
        self.assertIn('showHardwareStatus(R.string.toast_copied_to_clipboard)', hardware)

    def test_backup_outcomes_capture_identity_and_keep_background_delivery(self):
        controller = (APP / 'View/AndroidVaultController.kt').read_text()
        callback = controller.split('private fun backupFeedbackCallback()', 1)[1].split('private fun showFeedback', 1)[0]
        capture, body = callback.split('return UiBasedBackgroundTask.OutcomeCallback', 1)
        self.assertIn('val generation = VaultSession.generation()', capture)
        self.assertIn('val ownerKey = encryptionKey', capture)
        self.assertIn('VaultSession.isCurrent(generation)', body)
        self.assertIn('VaultSession.getKey() === ownerKey', body)
        self.assertIn('showVaultFeedback(notice.message, generation)', body)
        self.assertIn('if (!foreground)', body)
        self.assertIn('NotificationHelper.notify(app,', body)
        self.assertIn('AndroidBackupFeedback.completion(app, outcome, showSuccess = true)', body)
        self.assertIn('val success = notice.success', body)
        adapter = (APP / 'ui/AndroidBackupFeedback.kt').read_text()
        self.assertIn('BackupFeedbackPresentation.completion(', adapter)
        self.assertIn('is TaskOutcome.Cancelled -> BackupFeedbackOutcome.CANCELLED', adapter)
        self.assertNotIn('.payload', adapter)
        self.assertNotIn('.payload', body)
        backup = (APP / 'Activities/BackupActivity.kt').read_text()
        restore = backup.split('private fun restoreEntries(', 1)[1]
        self.assertIn('NotificationHelper.notify(app,', restore)
        self.assertIn('AndroidBackupFeedback.completion(app, outcome, showSuccess = false)', restore)

    def test_terminal_auth_failure_uses_shared_screen_and_revokes_authority_first(self):
        main = (APP / 'Activities/MainActivity.kt').read_text()
        rejected = main.split('if (!accepted) {', 1)[1].split('} else {', 1)[0]
        self.assertLess(rejected.index('VaultSession.lock('), rejected.index('showTerminalAuthenticationFailure()'))
        terminal = main.split('private fun showTerminalAuthenticationFailure()', 1)[1].split('/** Back closes', 1)[0]
        self.assertIn('composeVaultView?.clear()', terminal)
        self.assertIn('TerminalFailureComposeView(', terminal)
        self.assertIn('finishAndRemoveTask()', terminal)
        self.assertIn('terminalAuthenticationFailure || isFinishing()', main)
        auth = (APP / 'Activities/AuthenticateActivity.kt').read_text()
        terminal = auth.split('private fun showTerminalFailure(', 1)[1].split('override fun onSaveInstanceState', 1)[0]
        for required in ('clearPasswordInput()', 'sharedAuthentication?.close()', 'biometricAttempt.cancel()',
                         'hardwareAttempt.cancel()', 'TerminalFailureComposeView(', 'finishWithResult(false, null)'):
            self.assertIn(required, terminal)
        self.assertIn('if (terminalFailureMessage != 0 || !authForeground', auth)

    def test_terminal_host_draws_only_common_failure_content(self):
        host = (HOST / 'ComposeDialogViews.kt').read_text().split('class TerminalFailureComposeView(', 1)[1]
        self.assertIn('SharedStartupFailureScreen(title, message, closeLabel, onClose)', host)
        for native in ('TextView(', 'Button(', 'TextField(', 'AlertDialog('):
            self.assertNotIn(native, host)


if __name__ == '__main__':
    unittest.main()
