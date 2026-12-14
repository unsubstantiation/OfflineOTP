"""Tap/retention schemas and save lifecycle may not return to platform form builders."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class SharedChoiceSettingsFlowTest(unittest.TestCase):
    def test_activity_only_attaches_common_operation(self):
        source = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt').read_text()
        for retired in ('private fun showSharedTapAction', 'private fun showSharedBackupRetention', 'private fun showSharedAutoBackupMode', 'private fun showSharedSpecialFeatures'):
            self.assertNotIn(retired, source)
        block = source.split('private fun showSharedChoiceSettings(', 1)[1].split('private fun showSharedBooleanSettings(', 1)[0]
        for required in ('ChoiceSettingsComposeView(', 'AndroidChoiceSettings.flow(', 'isOwned()'):
            self.assertIn(required, block)
        for retired in ('items =', 'title =', 'labels', 'initialSelected', 'onConfirm =', 'applyTapAction', 'applyBackupRetention'):
            self.assertNotIn(retired, block)

    def test_common_owns_schema_validation_retry_and_revocation(self):
        common = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/ChoiceSettingsFlow.kt').read_text()
        for required in ('SINGLE_TAP', 'DOUBLE_TAP', 'BACKUP_RETENTION', 'AutomaticBackupRetention.KEEP_CHOICES',
                         'labels.keys == kind.values.toSet()', 'index !in enabledIndices',
                         'generation == port.generation()', 'port.save(kind, kind.values[index])',
                         'catch (_: Exception)', 'error = strings.saveFailed', 'fun close()'):
            self.assertIn(required, common)
        self.assertLess(common.index('port.save(kind, kind.values[index])'), common.index('val accepted = live()'))
        core = (ROOT / 'core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/BackupRetention.kt').read_text()
        self.assertIn('AutomaticBackupRetention.KEEP_CHOICES', core)
        for retired in ('import android.', 'R.string.', 'import java.'):
            self.assertNotIn(retired, common)

    def test_native_adapter_only_converts_catalog_storage_and_authority(self):
        source = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidChoiceSettings.kt').read_text()
        for required in ('synchronized(VaultSession.MutationLock)', 'if (!authorized())',
                         'values.distinct().size != values.size', 'return values.zip(labels).toMap()'):
            self.assertIn(required, source)
        for retired in ('ComposeView', 'initialSelected', 'onConfirm', 'indexOf', 'closeHost'):
            self.assertNotIn(retired, source)

    def test_disposal_and_failure_rendering_are_common(self):
        views = (ROOT / 'ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        block = views.split('class ChoiceSettingsComposeView(', 1)[1].split('class SingleChoiceSelectionComposeView(', 1)[0]
        self.assertIn('override fun onHostDismissed() { flow.close() }', block)
        self.assertIn('ChoiceSettingsFlowContent(flow, onSaved, onDismiss)', block)
        renderer = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedChoiceSettingsFlow.kt').read_text()
        self.assertIn('busy = flow.submitting, error = flow.error.ifEmpty { null }', renderer)
        self.assertIn('val saved = flow.submit(index)', renderer)

    def test_automatic_mode_readiness_is_a_shared_option_policy(self):
        common = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/ChoiceSettingsFlow.kt').read_text()
        self.assertIn('AUTO_BACKUP_MODE("Automatic backups", listOf("off", "new_entries", "all_edits"))', common)
        self.assertIn('value == "off" || automaticBackupReady', common)
        self.assertIn('fun automaticBackupReady(): Boolean = false', common)
        self.assertIn('val ready = port.automaticBackupReady()', common)
        self.assertIn('if (!live()) return false', common)
        renderer = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedChoiceSettingsFlow.kt').read_text()
        self.assertIn('message = flow.introduction, enabledIndices = flow.enabledIndices', renderer)
        native = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AndroidPreferencesPort.kt').read_text()
        block = native.split('fun Settings.applyAutoBackupMode(', 1)[1].split('enum class PolicyChecklist', 1)[0]
        self.assertIn('ChoiceSettingsKind.AUTO_BACKUP_MODE.optionEnabled(', block)
        self.assertNotIn('mode != Constants.AutoBackup.OFF', block)

    def test_special_features_has_common_schema_and_native_conversion_only(self):
        common = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/ChoiceSettingsFlow.kt').read_text()
        self.assertIn('SPECIAL_FEATURES("Special features", listOf("false", "true")', common)
        self.assertIn('"specialFeatures" -> SPECIAL_FEATURES', common)
        adapter = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/ui/AndroidChoiceSettings.kt').read_text()
        self.assertIn('settings.getSpecialFeatures().toString()', adapter)
        self.assertIn('settings.applySpecialFeatures(context, value.toBooleanStrict())', adapter)
        self.assertIn('R.string.about_dialog_special_features', adapter)
