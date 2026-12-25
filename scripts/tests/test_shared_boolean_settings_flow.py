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
        block = source.split('private fun showSettingsFlow(', 1)[1].split('private fun showSharedSearchFields', 1)[0]
        self.assertIn('SettingsFlowComposeView(', block)
        self.assertIn('AndroidSettingsFlows.of(', block)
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
        # The per-kind Android adapters are gone: `AndroidSettingsFlows` is the one storage
        # face, converting the shared table's typed values to preference-store types.
        source = (APP / 'ui/AndroidSettingsFlows.kt').read_text()
        for forbidden in ('ComposeView', 'ConfirmationSurface', 'initialSelected', 'PortableRow(',
                          'applyScreenPrivacy', 'applyInputProtection', 'applyVaultBehavior', 'applyBackupFileSelection'):
            self.assertNotIn(forbidden, source)
        self.assertIn('synchronized(VaultSession.MutationLock)', source)
        self.assertIn('fun locked(write: () -> Boolean): Boolean = synchronized(VaultSession.MutationLock) { live() && whileWriting(write) }', source)
        self.assertIn('setting.flag -> editor.putBoolean(key, value.toBooleanStrict())', source)

    def test_window_disposal_revokes_common_workflow(self):
        source = (ROOT / 'ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        block = source.split('class SettingsFlowComposeView(', 1)[1].split('class SingleChoiceSelectionComposeView(', 1)[0]
        self.assertIn('override fun onHostDismissed() { dialog.close() }', block)
        self.assertNotIn('ConfirmationSurface.MultiChoice(', block)

    def test_policy_schemas_and_effects_are_not_native_dialog_decisions(self):
        common = (COMMON / 'BooleanSettingsFlow.kt').read_text()
        for value in ('PANIC_WIPE_ACCOUNTS("accounts")', 'PANIC_RESET_SETTINGS("settings")'):
            self.assertIn(value, common)
        # The panic selection is no longer a platform policy function: the shared flows'
        # boolean port writes the selected fields' policy values, and Android's storage face
        # writes them as the string set the preference holds. Unknown selections cannot be
        # expressed — the fields are the enum, and indices outside it submit nothing.
        flows = (COMMON / 'SettingsFlows.kt').read_text()
        self.assertIn('mapOf(StoredSetting.PANIC to', flows)
        self.assertIn('kind.fields.filter { values[it] == true }', flows)
        self.assertIn('it.policyValue.orEmpty()', flows)
        self.assertNotIn('applyPanicActions', (APP / 'Utilities/AndroidPreferencesPort.kt').read_text())
        adapter = (APP / 'ui/AndroidSettingsFlows.kt').read_text()
        self.assertIn('setting == StoredSetting.PANIC -> editor.putStringSet(key, StoredSettings.words(value))', adapter)
