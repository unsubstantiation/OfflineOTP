"""The backup-source choice belongs to one common operation."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp'


class SharedBackupSourceFlowTest(unittest.TestCase):
    def test_activity_only_attaches_common_operation(self):
        source = (APP / 'Activities/SettingsActivity.kt').read_text()
        block = source.split('private fun showSharedBackupPasswordSource()', 1)[1].split('private fun showSharedRevealTimeout()', 1)[0]
        self.assertIn('BackupSourceComposeView(', block)
        self.assertIn('AndroidBackupSourceSettings.flow(', block)
        self.assertIn('isOwned()', block)
        for retired in ('items =', 'initialSelected', 'hasLegacyBackupPassword', 'applyBackupPasswordSource', 'applyVaultCopyBackupSource', 'index =='):
            self.assertNotIn(retired, block)
        self.assertNotIn('private fun confirmLegacyBackupPasswordRemoval', source)

    def test_selection_is_session_bound_before_and_after_the_save(self):
        common = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/BackupSourceFlow.kt').read_text()
        self.assertIn('port.authorized() && !closed && port.generation() == generation', common)
        submit = common.split('fun submit(index: Int)', 1)[1].split('fun close()', 1)[0]
        save = submit.index('port.save(choices[index])')
        self.assertLess(submit.index('if (!live()) return false'), save)
        self.assertLess(save, submit.rindex('if (!live()) return false'))
        self.assertLess(submit.rindex('if (!live()) return false'), submit.index('closed = true'))
        self.assertIn('finally { submitting = false }', submit)
        native = (APP / 'ui/AndroidBackupSourceSettings.kt').read_text()
        self.assertIn('synchronized(VaultSession.MutationLock)', native)
        self.assertIn('if (!authorized())', native)
        self.assertNotIn('ComposeView', native)
        writer = (APP / 'Utilities/AndroidPreferencesPort.kt').read_text().split('fun Settings.applyBackupPasswordSource(', 1)[1].split('fun Settings.applyVaultCopyBackupSource(', 1)[0]
        self.assertEqual(1, writer.count('.commit()'))
        # Changing the source keeps a stored separate password.
        self.assertNotIn('settings_key_backup_password_enc', writer)

    def test_shared_renderer_and_native_disposal_close_the_flow(self):
        renderer = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedBackupSourceFlow.kt').read_text()
        self.assertIn('onDismiss = { flow.close(); onDismiss() }', renderer)
        views = (ROOT / 'ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        block = views.split('class BackupSourceComposeView(', 1)[1].split('class ChoiceSettingsComposeView(', 1)[0]
        self.assertIn('override fun onHostDismissed() { flow.close() }', block)
        self.assertIn('SettingsFlowDialog.BackupSource(flow)', block)
