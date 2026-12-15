"""Backup-source choices and deletion consent belong to one common operation."""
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

    def test_consent_is_stage_and_session_bound_and_failure_retains_the_stage(self):
        common = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/BackupSourceFlow.kt').read_text()
        for required in ('stage != BackupSourceStage.REMOVE_LEGACY', 'stage = BackupSourceStage.REMOVE_LEGACY',
                         'port.generation() == generation', 'persist(source, removeLegacy = false)',
                         'persist(BackupPasswordSource.VAULT_PASSWORD, removeLegacy = true)',
                         'catch (_: Exception)', 'val accepted = live()', 'finally { submitting = false }'):
            self.assertIn(required, common)
        self.assertLess(common.index('port.save(source, removeLegacy)'), common.index('val accepted = live()'))
        native = (APP / 'ui/AndroidBackupSourceSettings.kt').read_text()
        self.assertIn('synchronized(VaultSession.MutationLock)', native)
        self.assertIn('if (!authorized())', native)
        self.assertNotIn('ComposeView', native)
        self.assertNotIn('stage =', native)
        writer = (APP / 'Utilities/AndroidPreferencesPort.kt').read_text().split('fun Settings.applyBackupPasswordSource(', 1)[1].split('fun Settings.applyVaultCopyBackupSource(', 1)[0]
        self.assertIn('useLogin && hasLegacyBackupPassword(context) && !removeLegacy', writer)
        self.assertEqual(1, writer.count('.commit()'))
        self.assertNotIn('settings_key_backup_password_enc', writer)

    def test_shared_renderer_and_native_disposal_cover_both_stages(self):
        renderer = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedBackupSourceFlow.kt').read_text()
        self.assertIn('BackupSourceStage.CHOOSE -> ConfirmationSurfaceContent(ConfirmationSurface.SingleChoice(', renderer)
        self.assertIn('BackupSourceStage.REMOVE_LEGACY -> ConfirmationSurfaceContent(', renderer)
        self.assertIn('complete(flow.confirmLegacyRemoval())', renderer)
        views = (ROOT / 'ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        block = views.split('class BackupSourceComposeView(', 1)[1].split('class ChoiceSettingsComposeView(', 1)[0]
        self.assertIn('override fun onHostDismissed() { flow.close() }', block)
        self.assertIn('BackupSourceFlowContent(flow, onSaved, onDismiss)', block)
