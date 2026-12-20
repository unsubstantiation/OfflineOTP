"""Every desktop plaintext export family enters one typed common phase selector."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


class PlaintextExportPhaseOwnerTest(unittest.TestCase):
    def test_all_four_desktop_flows_only_project_status_values_and_native_effects(self):
        host = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        for exporter, kind, selection in (
            ('archiveExporter', 'ARCHIVE', 'Archive'), ('passwordExporter', 'PASSWORDS', 'Password'),
            ('emailExporter', 'EMAIL', 'Credentials'), ('thunderbirdExporter', 'THUNDERBIRD', 'Credentials')
        ):
            block = host.split(exporter + '.pending?.let { request ->', 1)[1].split('\n    }\n', 1)[0]
            self.assertIn('PlaintextExportPresentationContent(PlaintextExportPresentation(', block)
            self.assertIn('phase = request.status,', block)
            self.assertNotIn('takeUnless', block)
            self.assertIn('PlaintextExportPresentation.Selection.' + selection + '(', block)
            self.assertIn('kind = PlaintextExportKind.' + kind, block)
            self.assertIn(exporter + '.choose(request,', block)
            self.assertIn(exporter + '.confirm(request, lifetime::checkActive)', block)
            self.assertIn(exporter + '.pending === request', block)
            self.assertIn('DesktopSavePicker.', block)
            for forbidden in ('if (request.status ==', 'else PlaintextExportNoticeContent(', 'TransferSurfaceContent('):
                self.assertNotIn(forbidden, block)

    def test_common_owner_selects_only_narrowly_typed_requests_and_retains_notice_dispatch(self):
        owner = (COMMON / 'PlaintextExportPresentation.kt').read_text()
        for variant, request in (('Archive', 'TransferSurface.Archive'), ('Password', 'TransferSurface.Password'),
                                 ('Credentials', 'CredentialExportSelection')):
            self.assertIn('class ' + variant + '(val request: ' + request + ')', owner)
            self.assertIn('is PlaintextExportPresentation.Selection.' + variant + ' ->', owner)
        self.assertIn('fun selectedForm(): Selection? = if (notice == null) selection() else null', owner)
        self.assertIn('PlaintextExportPhase.SELECT -> return null', owner)
        self.assertIn('private fun noticeFor(', owner)
        self.assertIn('if (notice != null) PlaintextExportNoticeContent(notice)', owner)
        self.assertIn('null -> Unit', owner)
        for forbidden in ('@Composable () ->', 'remember(', 'import android.', 'import java.',
                          'ByteArray', 'Database.Entry', 'DesktopSavePicker', 'data class '):
            self.assertNotIn(forbidden, owner)
        self.assertIn('PlaintextExportSelection(redacted)', owner)
        self.assertIn('PlaintextExportPresentation(redacted)', owner)

    def test_old_credential_only_phase_owner_is_removed_not_left_as_an_alternate_renderer(self):
        credential = (COMMON / 'CredentialExportSelection.kt').read_text()
        self.assertNotIn('class CredentialExportPresentation', credential)
        self.assertNotIn('PlaintextExportNoticeContent(', credential)
        native = (ROOT / 'ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        self.assertIn('CredentialExportSelectionContent(selection)', native)
        portable = (COMMON / 'SharedPortableSurface.kt').read_text()
        for kind in ('Archive', 'Password'):
            self.assertIn('TransferSurfaceContent(TransferSurface.' + kind + '(', portable)
        transfer = (COMMON / 'TransferSurface.kt').read_text()
        for kind in ('Archive', 'Password'):
            self.assertIn('is TransferSurface.' + kind + ' ->', transfer)
