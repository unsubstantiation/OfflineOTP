"""Card-display workflow ownership must remain common across native attachments."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class SharedCardDisplayFlowTest(unittest.TestCase):
    def test_android_activities_only_attach_the_common_operation(self):
        for name, start, end in (
            ('MainActivityDialogs', 'internal fun MainActivity.openCardDisplayDialog()', 'internal fun'),
            ('SettingsActivity', 'private fun showSharedCardDisplay()', 'private fun showSharedAutoLock'),
        ):
            source = (ROOT / f'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/{name}.kt').read_text()
            block = source.split(start, 1)[1].split(end, 1)[0]
            self.assertIn('AndroidCardDisplaySettings.flow(', block)
            self.assertIn('isOwned()', block)
            for retired in ('applyCardDisplaySelection', 'failed = true', 'onSave =', 'currentCardDisplaySelection'):
                self.assertNotIn(retired, block)

    def test_all_save_paths_use_one_execution_owner(self):
        common = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/CardDisplayFlow.kt').read_text()
        self.assertIn('CardDisplaySubmission.submit(controller,', common)
        self.assertIn('controller.beginPreferences(', common)
        self.assertIn('controller.completePreferences(', common)
        self.assertIn('controller.ownsSubmission(request)', common)
        self.assertLess(common.index('port.persist(request.values)'), common.index('val live ='))
        swift = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        self.assertIn('CardDisplaySubmission.shared.submit(controller: controller, port: port)', swift)
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        self.assertIn('CardDisplayFlowContent(displayFlow,', desktop)
        self.assertNotIn('SettingsSurfaceContent(SettingsSurface.CardDisplay(', desktop)

    def test_android_disposal_revokes_workflow(self):
        source = (ROOT / 'ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        block = source.split('class CardDisplayComposeView(', 1)[1].split('/** Shared inactivity', 1)[0]
        self.assertIn('override fun onHostDismissed() { flow.close() }', block)
        self.assertIn('CardDisplayFlowContent(flow, onSaved, onDismiss, strings)', block)

    def test_portable_form_uses_common_field_vocabulary(self):
        source = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPortableSurface.kt').read_text()
        self.assertIn('CardDisplayFields.values(selection).forEach', source)
        self.assertNotIn('surfaceActions.change("layout", selection.layout.name)', source)

    def test_desktop_has_no_partial_write_or_platform_completion_fallback(self):
        source = (ROOT / 'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopLayoutSettings.kt').read_text()
        for retired in ('fun cascade(', 'layoutSteps(', 'legacyFailed', 'writeHideIssuer',
                        'writeLabelDisplay', 'writeTapSingle', 'writeTapDouble', 'catch (_:', 'request.failed ='):
            self.assertNotIn(retired, source)
        self.assertEqual(1, source.count('fun submit('))
        self.assertIn('private val writeSelection: (PortableCardDisplaySelection) -> Boolean', source)
        self.assertIn('private val epoch = request.generation', source)
        self.assertIn('Request(read(), state.generation)', source)
        self.assertIn('CardDisplayFlow(object : CardDisplayPort', source)
        self.assertIn('controller::trySaveCardDisplaySelection', source)
