"""Boolean preference schemas/workflows must not move back into platform form builders."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'
APP = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp'


class SharedBooleanSettingsFlowTest(unittest.TestCase):
    def test_activity_only_attaches_a_capability_backed_common_form(self):
        source = (APP / 'Activities/SettingsActivity.kt').read_text()
        for old in ('showSharedScreenPrivacy', 'showSharedInputProtection', 'showSharedVaultBehavior', 'showSharedBackupFiles'):
            self.assertNotIn('private fun ' + old, source)
        block = source.split('private fun showSharedBooleanSettings(', 1)[1].split('private fun showSharedSearchFields', 1)[0]
        self.assertIn('BooleanSettingsComposeView(', block)
        self.assertIn('AndroidBooleanSettings.flow(', block)
        self.assertIn('applyScreenshotPolicyForForeground()', block)
        for presentation in ('initialSelected', 'items =', 'title =', 'indices', 'buildSet', 'MultiChoiceSelectionComposeView('):
            self.assertNotIn(presentation, block)

    def test_schema_and_submission_are_platform_free(self):
        source = (COMMON / 'BooleanSettingsFlow.kt').read_text()
        for kind in ('SCREEN_PRIVACY', 'INPUT_PROTECTION', 'VAULT_BEHAVIOR', 'BACKUP_FILES'):
            self.assertIn(kind, source)
        for dependency in ('import android.', 'import java.', 'R.string.', 'SharedPreferences'):
            self.assertNotIn(dependency, source)
        self.assertIn('port.generation() == generation', source)
        self.assertIn('closed || submitting || !live()', source)
        self.assertIn('port.save(kind, values.toMap())', source)
        self.assertIn('error = words(BooleanSettingsText.SAVE_FAILED)', source)

    def test_android_adapter_only_translates_and_converts_storage_types(self):
        source = (APP / 'ui/AndroidBooleanSettings.kt').read_text()
        for forbidden in ('ComposeView', 'ConfirmationSurface', 'initialSelected', 'indices', 'joinToString', 'PortableRow('):
            self.assertNotIn(forbidden, source)
        self.assertIn('synchronized(VaultSession.MutationLock)', source)
        for writer in ('applyScreenPrivacy', 'applyInputProtection', 'applyVaultBehavior', 'applyBackupFileSelection'):
            self.assertIn(writer, source)

    def test_window_disposal_revokes_common_workflow(self):
        source = (ROOT / 'ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        block = source.split('class BooleanSettingsComposeView(', 1)[1].split('/** Shared multi-choice', 1)[0]
        self.assertIn('override fun onHostDismissed() { flow.close() }', block)
        self.assertIn('BooleanSettingsFlowContent(flow, onSaved, onDismiss)', block)
        self.assertNotIn('ConfirmationSurface.MultiChoice(', block)

    def test_policy_schemas_and_effects_are_not_native_dialog_decisions(self):
        activity = (APP / 'Activities/SettingsActivity.kt').read_text()
        self.assertNotIn('private fun showSharedPolicyChecklist', activity)
        common = (COMMON / 'BooleanSettingsFlow.kt').read_text()
        for value in ('PANIC_WIPE_ACCOUNTS("accounts")', 'PANIC_RESET_SETTINGS("settings")',
                      'ENCRYPTED_BACKUP_BROADCAST("encrypted")'):
            self.assertIn(value, common)
        self.assertIn('val requestNotificationPermissionOnSave: Boolean get() = saved &&', common)
        native = (APP / 'Utilities/AndroidPreferencesPort.kt').read_text()
        policy = native.split('enum class PolicyChecklist(', 1)[1].split('fun Settings.applyPolicyChecklist(', 1)[0]
        self.assertIn('schema.fields.map { requireNotNull(it.policyValue) }', policy)
        self.assertNotIn('setOf("accounts"', policy)
        adapter = (APP / 'ui/AndroidBooleanSettings.kt').read_text()
        self.assertIn('if (policyLabels == null) emptyMap()', adapter)
        self.assertIn('values.toSet() != policy.allowed', adapter)
