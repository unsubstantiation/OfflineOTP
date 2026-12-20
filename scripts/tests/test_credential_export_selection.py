"""Credential checklists and select/result presentation belong to a common owner."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


class CredentialExportSelectionTest(unittest.TestCase):
    def test_all_three_hosts_reach_common_selection_without_changing_generic_search(self):
        portable = (COMMON / 'SharedPortableSurface.kt').read_text()
        exports = portable.split('"fairEmailExportSelect", "thunderbirdExportSelect" ->', 1)[1].split('"searchIncludes" ->', 1)[0]
        self.assertIn('CredentialExportSelectionContent(CredentialExportSelection(', exports)
        for metadata in ('busy = dialog.busy', 'error = dialog.message.ifEmpty { null }',
                         'initialSelected = initialSelected', 'surfaceActions.change("selectedIndices", mapped)',
                         'choiceRows.getOrNull(idx)?.key?.removePrefix("choice:")'):
            self.assertIn(metadata, exports)
        search = portable.split('"searchIncludes" ->', 1)[1].split('"backupExportDialog" ->', 1)[0]
        self.assertIn('PreferenceChecklistSurfaceContent(dialog, dialogKey,', search)
        renderer = (COMMON / 'SharedSearchFieldsFlow.kt').read_text()
        self.assertIn('ConfirmationSurfaceContent(ConfirmationSurface.MultiChoice(', renderer)
        self.assertIn('busy = state.busy', renderer)
        android = (ROOT / 'ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        seam = android.split('class CredentialExportSelectionComposeView(', 1)[1]
        self.assertIn('CredentialExportSelectionContent(selection)', seam)
        self.assertIn('override fun confirmSelection(selected: Set<Int>) = selection.confirm(selected)', seam)
        self.assertIn('initialSelected: Set<Int> = emptySet()', seam)
        native = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivityImportExport.kt').read_text()
        self.assertEqual(2, native.count('CredentialExportSelectionComposeView('))
        self.assertIn('if (!owned) return@CredentialExportSelectionComposeView', native)
        self.assertIn('VaultSession.isCurrent(selectionGeneration)', native)

    def test_desktop_projects_phases_and_guarded_file_effects_not_form_branches(self):
        host = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        self.assertEqual(4, host.count('PlaintextExportPresentationContent(PlaintextExportPresentation('))
        for exporter in ('emailExporter', 'thunderbirdExporter'):
            block = host.split(exporter + '.pending?.let { request ->', 1)[1].split('\n    }\n', 1)[0]
            self.assertIn('phase = request.status,', block)
            self.assertNotIn('takeUnless', block)
            self.assertNotIn('ConfirmationSurfaceContent(', block)
            self.assertNotIn('if (request.status == PlaintextExportStatus.SELECT)', block)
            self.assertIn(exporter + '.choose(request, selected, target, lifetime::checkActive)', block)
            self.assertIn('selectFile(FilePickerPurpose.', block)
            self.assertIn(exporter + '.pending === request', block)
            self.assertIn('CredentialExportSelection.emailExport(', block)
            self.assertIn('chooseFile = true', block)
            self.assertNotIn('initialSelected = request.candidates.indices.toSet()', block)

    def test_common_admission_snapshots_and_phase_ownership_have_no_native_authority(self):
        owner = (COMMON / 'CredentialExportSelection.kt').read_text()
        for admission in ('val items = items.toList()', 'initialSelected.filter { it in this.items.indices }.toSet()',
                          '!active || busy || confirming || selected.isEmpty()', 'selected.any { it !in items.indices }',
                          'onConfirm(selected.toSet())', 'active = false; onDismiss()'):
            self.assertIn(admission, owner)
        for forbidden in ('import java.', 'import android.', 'ByteArray', 'Database.Entry', 'rememberSaveable', 'data class '):
            self.assertNotIn(forbidden, owner)
        self.assertIn('CredentialExportSelection(redacted)', owner)
        self.assertIn('CredentialExportChecklist.initialSelection(items.size)', owner)
        self.assertIn('CredentialExportChecklist.describe(operation, chooseFile, words)', owner)
        phase_owner = (COMMON / 'PlaintextExportPresentation.kt').read_text()
        self.assertIn('PlaintextExportPresentation(redacted)', phase_owner)
        self.assertIn('if (notice == null) selection() else null', phase_owner)
        self.assertIn('if (notice != null) PlaintextExportNoticeContent(notice)', phase_owner)
