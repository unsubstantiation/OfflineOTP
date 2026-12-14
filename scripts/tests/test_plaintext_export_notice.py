"""Plaintext write/acknowledgement presentation is common, not four host when blocks."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


class PlaintextExportNoticeTest(unittest.TestCase):
    def test_common_owner_decides_button_meaning_and_messages(self):
        common = (COMMON / 'PlaintextExportNotice.kt').read_text()
        self.assertIn('if (phase == PlaintextExportPhase.CONFIRM) onExport() else onDismiss()', common)
        self.assertIn('message = notice.strings.message(notice)', common)
        self.assertIn('onConfirm = notice::confirm', common)
        self.assertNotIn('data class ', common)
        for forbidden in ('import java.', 'import android.', 'ByteArray', 'rememberSaveable'):
            self.assertNotIn(forbidden, common)

    def test_all_four_desktop_flows_pass_guarded_write_effects_and_no_wording(self):
        host = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        self.assertNotIn('PlaintextExportNoticeContent(PlaintextExportNotice(', host)
        self.assertEqual(4, host.count('PlaintextExportPresentationContent(PlaintextExportPresentation('))
        selection = (COMMON / 'PlaintextExportPresentation.kt').read_text()
        self.assertIn('if (notice != null) PlaintextExportNoticeContent(notice)', selection)
        for kind, exporter in (('ARCHIVE', 'archiveExporter'), ('PASSWORDS', 'passwordExporter'),
                               ('EMAIL', 'emailExporter'), ('THUNDERBIRD', 'thunderbirdExporter')):
            self.assertIn('kind = PlaintextExportKind.' + kind, host)
            self.assertIn('onExport = { ' + exporter + '.confirm(request, lifetime::checkActive) }', host)
            self.assertIn('onDismiss = { ' + exporter + '.dismiss(request) }', host)
        for removed in ('Writing plaintext', 'Export plaintext secrets',
                        'partial plaintext file may remain'):
            self.assertNotIn(removed, host)
        self.assertNotIn('fun PlaintextExportStatus.toNoticePhase', host)
        self.assertIn('PlaintextExportPhase.SELECT -> return null', selection)
