"""Android freezes a migration batch's issuer choice through native scanning and final install."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class AndroidMigrationIssuerPolicyTest(unittest.TestCase):
    def test_first_source_policy_is_carried_through_native_scanning_and_collection(self):
        activity = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivity.kt').read_text()
        importer = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivityImportExport.kt').read_text()
        self.assertIn('migrationScanAllowAdditional: Boolean?', activity)
        self.assertIn('addQRCode(result.getContents(), allowAdditional)', activity)
        self.assertIn('addQRCode(contents, allowAdditional)', activity)
        self.assertIn('onChooseImage = { allow -> nextSource(true, allow) }', importer)
        self.assertIn('onScanCamera = { allow -> nextSource(false, allow) }', importer)
        self.assertIn('readMigrationPart(text, epoch, request.allowAdditional)', importer)
        self.assertIn('MigrationBatchCollector(epoch, allowAdditional)', importer)
        self.assertIn('onReady(entries, batchAllowsAdditional)', importer)

    def test_final_confirmation_applies_the_captured_policy_before_atomic_import(self):
        importer = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivityImportExport.kt').read_text()
        confirm = importer.split('internal fun MainActivity.showMigrationConfirmation(', 1)[1].split(
            '/** Clears every owned account', 1)[0]
        self.assertIn('PendingMigrationImport(entries, epoch, allowAdditional)', confirm)
        self.assertIn('MigrationDuplicateIssuerPolicy().plan(', confirm)
        self.assertIn('allowAdditional = pending.allowAdditional', confirm)
        self.assertLess(confirm.index('MigrationDuplicateIssuerPolicy().plan('), confirm.index('currentAdapter.importEntries(accepted)'))
        self.assertIn('outcome.skipped + issuerSelection.skipped', confirm)
