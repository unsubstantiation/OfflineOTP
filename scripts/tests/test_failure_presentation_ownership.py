"""Typed failure metadata crosses the host seam; recovery prose does not."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultFailureStrings.kt'
DESKTOP_COMPOSE = ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose'


def _host_text():
    return '\n'.join(p.read_text() for p in sorted(DESKTOP_COMPOSE.glob('*.kt')))


class FailurePresentationOwnershipTest(unittest.TestCase):
    def test_host_exhaustively_maps_failures_without_wording(self):
        host = _host_text()
        for engine, target, cases in (
            ('DesktopEntryCreation.Failure', 'EntryFailureKind', ('INVALID_INPUT', 'SAVE_FAILED')),
            ('DesktopEntryEditing.Failure', 'EntryFailureKind', ('INVALID_INPUT', 'SAVE_FAILED')),
            ('DesktopEncryptedExport.Failure', 'BackupExportFailureKind', ('PASSWORD', 'EXISTS', 'EXPORT')),
            ('VaultController.Failure', 'VaultOpenFailureKind', ('MISSING', 'AUTHENTICATION_FAILED', 'CORRUPT', 'IO_FAILURE', 'ALREADY_EXISTS', 'INVALID_INPUT')),
        ):
            for case in cases:
                self.assertIn(engine + '.' + case + ' -> ' + target + '.' + case, host)
        for request, editing in (('addRequest', 'false'), ('editRequest', 'true')):
            self.assertIn('VaultFailureStrings().entry(' + request + '.failure?.toPresentationFailure(), editing = ' + editing + ')', host)
        self.assertIn('VaultFailureStrings().backup(exportRequest.failure?.toPresentationFailure())', host)
        self.assertIn('VaultFailureStrings().unlock(VaultOpenFailureKind.HARDWARE)', host)
        self.assertNotIn('error = when (addRequest.failure)', host)
        self.assertNotIn('error = when (editRequest.failure)', host)
        self.assertNotIn('error = when (exportRequest.failure)', host)

    def test_recovery_copy_has_one_owner_and_no_exception_payload(self):
        host, common = _host_text(), COMMON.read_text()
        for sentence in ('The original entry was retained', 'A partial file may remain',
                         'A missing, invalid or outdated enrollment also requires password unlock.',
                         'Saving pauses other edits and runs in the background.'):
            self.assertIn(sentence, common)
            self.assertNotIn(sentence, host)
        for forbidden in ('Throwable', 'Exception', 'ByteArray', 'CharArray', 'import java.', 'import android.'):
            self.assertNotIn(forbidden, common)
        self.assertIn('val controller: VaultControllerStrings = VaultSentences.controller', common)
        self.assertIn('VaultOpenFailureKind.AUTHENTICATION_FAILED -> controller.authenticationFailed', common)
        self.assertIn('VaultOpenFailureKind.ALREADY_EXISTS -> controller.vaultAlreadyExists', common)
