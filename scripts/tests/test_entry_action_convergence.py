"""Entry-action form selection and admission have a common owner, not host-local dialog switches."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


class EntryActionConvergenceTest(unittest.TestCase):
    def test_standalone_leaves_have_only_the_common_owner_as_a_caller(self):
        leaves = ('SharedEntryPinDialog', 'EntryCounterDialog', 'TagsDialog', 'EntryDetailsDialog',
                  'SharedThumbnailPickerDialog', 'QrCodeDialog')
        for leaf in leaves:
            callers = []
            for module in ('ui', 'ui-foundation', 'desktop-compose'):
                for path in (ROOT / module / 'src').rglob('*.kt'):
                    if 'Test' not in path.name and path.name != leaf + '.kt' and leaf + '(' in path.read_text():
                        callers.append(path.name)
            self.assertEqual(['EntryActionSurface.kt'], callers, leaf)
        owner = (COMMON / 'EntryActionSurface.kt').read_text()
        for variant in ('Pin', 'Number', 'Tags', 'Artwork', 'Details', 'QrBitmap', 'QrMatrix'):
            self.assertIn('is EntryActionSurface.' + variant + ' ->', owner)
        for forbidden in ('import android.', 'java.io.', 'DesktopEntryActions', 'VaultSession', 'EmailMaterial'):
            self.assertNotIn(forbidden, owner)

    def test_desktop_only_projects_reveal_filtered_data_and_guarded_effects(self):
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        block = desktop.split('entryActions.pending?.let { actionRequest ->', 1)[1].split('val request = dialogs.pending', 1)[0]
        self.assertIn('EntryActionPresentationContent(EntryActionPresentation(', block)
        self.assertNotIn('when (actionRequest.surface)', block)
        self.assertNotIn('EntryActionSurfaceContent(', block)
        for value in ('kind = actionRequest.surface', 'detailsText = actionRequest.detailsText.takeIf { revealed }',
                      'if (revealed) actionRequest.qrMatrix?.bits.orEmpty() else ""',
                      'submitTags(actionRequest, selectedStates, lifetime::checkActive)',
                      'submitThumbnail(actionRequest, chosen, lifetime::checkActive)',
                      'submitCounter(actionRequest, value, presenter.isRevealed(actionRequest.entryId), lifetime::checkActive)',
                      'entryActions.dismiss(actionRequest)'):
            self.assertIn(value, block)
        effects = (ROOT / 'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEntryActions.kt').read_text()
        self.assertIn('PortableEntryActionKind as Surface', effects)
        self.assertNotIn('enum class Surface', effects)
        self.assertIn('!current(request)', effects)

    def test_portable_requests_preserve_busy_errors_and_safe_qr_fallback(self):
        portable = (COMMON / 'SharedPortableSurface.kt').read_text()
        for variant in ('Pin', 'Number', 'Tags', 'Artwork', 'Details', 'QrMatrix'):
            self.assertIn('EntryActionSurfaceContent(EntryActionSurface.' + variant + '(', portable)
        qr = portable.split('"qr", "qrFromEdit" ->', 1)[1].split('"archiveExport" ->', 1)[0]
        self.assertNotIn('PortableSurfaceDialog(', qr)
        self.assertIn('unavailableMessage =', qr)
        self.assertNotIn('matrixSize * matrixSize', qr)
        tags = portable.split('"tagEdit" ->', 1)[1].split('"sort" ->', 1)[0]
        self.assertIn('busy = dialog.busy', tags)
        self.assertIn('dismissOnConfirm = false', tags)
        owner = (COMMON / 'EntryActionSurface.kt').read_text()
        for guard in ('matrixSize.toLong() * matrixSize', 'matrixSize in 1..1024',
                      'catalogNames.distinct()', 'states.toMap()', 'tagCounts.toMap()',
                      'actions.toList()', 'active && !busy', 'EntryActionSurface(redacted)',
                      'LaunchedEffect(presentation.inputKey)'):
            self.assertIn(guard, owner)
        self.assertIn('fun valid(value: String): Boolean = value.length <= 20 && isValid(value)', owner)
