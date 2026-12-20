"""Search fields have one common schema, renderer and operation owner, not matched native forms."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'
FOUNDATION = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'
ANDROID = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp'


class SharedSearchFieldsFlowTest(unittest.TestCase):
    def test_both_android_routes_only_attach_the_common_flow(self):
        for filename, signature in (
            ('MainActivityDialogs.kt', 'fun MainActivity.openSearchFieldsDialog()'),
            ('SettingsActivity.kt', 'private fun showSharedSearchFields()'),
        ):
            source = (ANDROID / 'Activities' / filename).read_text()
            block = source.split(signature, 1)[1].split('\n    }', 1)[0]
            self.assertIn('SearchFieldsComposeView', block)
            self.assertIn('AndroidSearchFields.flow(', block)
            for native_presentation in ('MultiChoiceSelectionComposeView', 'getStringArray(', 'initialSelected',
                                        'SearchIncludes.values()', 'indices.sorted()', 'listOf('):
                self.assertNotIn(native_presentation, block)

    def test_portable_and_native_compositions_use_one_leaf(self):
        source = (FOUNDATION / 'SharedPortableSurface.kt').read_text()
        self.assertIn('"searchIncludes" -> PreferenceChecklistSurfaceContent(', source)
        common = (FOUNDATION / 'SharedSearchFieldsFlow.kt').read_text()
        self.assertIn('PreferenceChecklistSurfaceContent(state, flow,', common)
        self.assertIn('flow.confirm()', common)
        android = (ROOT / 'ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        host = android.split('class SearchFieldsComposeView(', 1)[1].split('/** Shared multi-choice', 1)[0]
        self.assertIn('SearchFieldsFlowContent(flow, onSaved, onDismiss)', host)
        self.assertIn('override fun onHostDismissed() { flow.close() }', host)
        self.assertNotIn('ConfirmationSurface.MultiChoice(', host)

    def test_desktop_does_not_assemble_the_dialog(self):
        source = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        block = source.split('    if (showSearchFields) {', 1)[1].split('    val activeAppearance', 1)[0]
        self.assertIn('SearchFieldsFlow(', block)
        self.assertIn('SearchFieldsFlowContent(', block)
        for duplicated in ('ConfirmationSurface.MultiChoice(', 'initialSelected', 'title =', 'items ='):
            self.assertNotIn(duplicated, block)
        self.assertIn('onDispose { searchFlow.close() }', block)

    def test_flow_uses_the_existing_portable_operation_protocol(self):
        source = (CONTRACT / 'SearchFieldsFlow.kt').read_text()
        for operation in ('controller.searchSurface(initial)', 'controller.beginPreferences(',
                          'controller.completePreferences(', 'controller.close()'):
            self.assertIn(operation, source)
        self.assertNotIn('import android.', source)
        self.assertNotIn('import java.', source)
        self.assertNotIn('listOf("LABEL", "ISSUER")', source)
