"""Numeric preference policy/workflow must stay common; native windows only attach it."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class SharedNumericSettingsFlowTest(unittest.TestCase):
    def test_activity_has_no_numeric_schema_or_completion_branch(self):
        source = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/SettingsActivity.kt').read_text()
        block = source.split('private fun showSharedRevealTimeout()', 1)[1].split('private fun showSharedChoiceSettings(', 1)[0]
        for required in ('NumericPreferenceComposeView(', 'AndroidNumericSettings.revealTimeout(', 'isOwned()'):
            self.assertIn(required, block)
        for retired in ('minimum =', 'maximum =', 'initialValue =', 'applyRevealTimeout', 'onSave =', 'R.integer.'):
            self.assertNotIn(retired, block)

    def test_editor_and_writer_use_one_common_range(self):
        common = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/NumericSettingsFlow.kt').read_text()
        self.assertIn('REVEAL_TIMEOUT = NumericSettingsSchema(5, 60)', common)
        self.assertIn('schema.accepts(it)', common)
        self.assertIn('generation == port.generation()', common)
        self.assertIn('catch (_: Exception)', common)
        self.assertLess(common.index('port.save(text.toInt())'), common.index('val accepted = live()'))
        writer = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/AndroidPreferencesPort.kt').read_text()
        block = writer.split('fun Settings.applyRevealTimeout(', 1)[1].split('/** Manual export', 1)[0]
        self.assertIn('NumericSettingsSchema.REVEAL_TIMEOUT.accepts(seconds)', block)
        self.assertNotIn('coerceIn', block)

    def test_native_window_disposal_and_retry_draft(self):
        source = (ROOT / 'ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        block = source.split('class NumericPreferenceComposeView(', 1)[1].split('/** Single-use bridge', 1)[0]
        self.assertIn('override fun onHostDismissed() { flow.close() }', block)
        self.assertIn('NumericSettingsFlowContent(flow, onSaved, onDismiss)', block)
        self.assertNotIn('toIntOrNull', block)
        renderer = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedNumericSettingsFlow.kt').read_text()
        for required in ('initialCounter = flow.draft', 'isValid = flow::valid', 'clearOnSubmit = false', 'flow.error.ifEmpty { null }'):
            self.assertIn(required, renderer)
        leaf = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EntryCounterDialog.kt').read_text()
        self.assertIn('clearOnSubmit: Boolean = true', leaf)
        self.assertIn('if (clearOnSubmit) value = ""', leaf)
