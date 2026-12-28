"""Progress/results cannot acquire write authority while presentation leaves the host."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'
DESKTOP_COMPOSE = ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose'


def _host_text():
    return '\n'.join(p.read_text() for p in sorted(DESKTOP_COMPOSE.glob('*.kt')))


class OperationNoticeOwnershipTest(unittest.TestCase):
    def test_requests_have_only_acknowledgement_effects(self):
        owner = (COMMON / 'VaultOperationNotice.kt').read_text()
        self.assertEqual(1, owner.count('ConfirmationSurfaceContent('))
        self.assertIn('fun confirm() = onDismiss()', owner)
        for forbidden in ('data class ', 'onExport', 'onSubmit', 'onWrite', 'CharArray', 'ByteArray',
                          'import android.', 'import java.', 'rememberSaveable'):
            self.assertNotIn(forbidden, owner)
        self.assertIn('onConfirm = notice::confirm, onDismiss = notice.onDismiss', owner)

    def test_desktop_exhaustively_maps_engine_outcomes_without_presentation(self):
        host = _host_text()
        for outcome in ('DELETED', 'COUNTER_ADVANCED', 'PIN_SAVED', 'ADDED', 'SAVE_FAILED'):
            self.assertIn('DesktopEntryTransaction.Result.' + outcome + ' -> VaultTransactionOutcome.' + outcome, host)
        for phase in ('WRITING', 'SAVED', 'EXISTS', 'FAILED'):
            self.assertIn('PlaintextExportStatus.' + phase + ' -> SettingsExportPhase.' + phase, host)
        self.assertIn('PlaintextExportStatus.SELECT, PlaintextExportStatus.CONFIRM -> SettingsExportPhase.PREPARING', host)
        self.assertIn('outcome = transactionResult?.toNoticeOutcome(), onDismiss = { presenter.lock() }', host)
        for kind in ('WRITE_PENDING', 'SSHBOSS_SAVED', 'BACKUP_SAVED'):
            self.assertIn('kind = VaultAcknowledgementKind.' + kind, host)
        # A move's two refusals are chosen from the engine's outcome, not from a boolean flag.
        self.assertIn('DesktopEntryMove.Outcome.NOT_SAVED -> VaultAcknowledgementKind.MOVE_NOT_SAVED', host)
        self.assertIn('else -> VaultAcknowledgementKind.MOVE_FAILED', host)
        self.assertIn('VaultAcknowledgementKind.MOVE_NOT_SAVED -> moveNotSaved', (COMMON / 'VaultOperationNoticeStrings.kt').read_text())
        for prose in ('Saving the confirmed change in the background', 'No vault entries, passwords or authentication material',
                      'SSHBoss Key/Sessions saved in the selected format.', 'Could not move the entry. Its position or filter changed'):
            self.assertNotIn(prose, host)
            self.assertIn(prose, (COMMON / 'VaultOperationNoticeStrings.kt').read_text())

    def test_shared_words_keep_recovery_and_no_overwrite_disclosures(self):
        words = (COMMON / 'VaultOperationNoticeStrings.kt').read_text()
        for disclosure in ('cannot undo a write already started', 'preserve your backup', 'partial settings file may remain',
                           'nothing was overwritten', 'Cancel stops queued work', 'do not force quit'):
            self.assertIn(disclosure, words)
        self.assertIn('VaultTransactionOutcome.SAVE_FAILED -> saveFailed', words)
        self.assertIn('SettingsExportPhase.FAILED -> settingsFailed', words)
        self.assertIn('SettingsExportPhase.SAVED -> settingsSavedPrefix + notice.count + settingsSavedSuffix', words)
