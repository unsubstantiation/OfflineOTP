"""Source guards complement the Google export parser and device tests."""
import unittest
from pathlib import Path
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"


def body(text, signature):
    start = text.index(signature)
    # The host's members close at their own indent; functions moved to the split files close at
    # column 0. Match the declaration's own indentation so both are sliced correctly.
    line_start = text.rindex("\n", 0, start) + 1
    line_end = text.index("\n", start)
    declaration_indent = len(text[line_start:line_end]) - len(text[line_start:line_end].lstrip())
    closer = "\n" + " " * declaration_indent + "}\n"
    end = text.index(closer, start)
    return text[start:end]


class GoogleMigrationWiringTest(unittest.TestCase):
    def test_scanned_image_and_external_uris_reach_the_migration_importer(self):
        main = read_main_activity()
        # The scan result carries the batch's allow-additional flag through to the importer now.
        self.assertIn("addQRCode(result.getContents(), allowAdditional)", body(main, "override fun onActivityResult"))
        self.assertIn("ScanQRCodeFromFile.scanQRImage", body(main, "override fun onActivityResult"))
        self.assertIn("GoogleAuthenticatorMigration.isMigration(result)", body(main, "fun MainActivity.addQRCode"))
        action = body(main, "private fun checkIntent")
        self.assertIn("GoogleAuthenticatorMigration.isMigration(intentData)", action)
        self.assertIn("callingIntent.data = null", action)
        self.assertIn("addMigrationQRCode(intentData)", action)

    def test_batch_and_confirmation_are_session_owned_and_cleaned_up(self):
        main = read_main_activity()
        for lifecycle in ("override fun onVaultLocked", "override fun onDestroy"):
            self.assertIn("dismissMigrationImport()", body(main, lifecycle))
        cleanup = body(main, "fun MainActivity.dismissMigrationImport")
        self.assertIn("migrationCollector?.close()", cleanup)
        self.assertIn("pendingMigrationImport?.close()", cleanup)
        self.assertLess(cleanup.index("pendingMigrationImport?.close()"), cleanup.index("dialog?.dismiss()"))
        confirmation = body(main, "fun MainActivity.showMigrationConfirmation")
        self.assertIn("synchronized(VaultSession.MutationLock)", confirmation)
        self.assertIn("pending.take(VaultSession.generation(), authorized)", confirmation)
        # The confirmed batch is filtered through the duplicate-issuer policy before import.
        self.assertIn("currentAdapter.importEntries(accepted)", confirmation)
        self.assertIn("MigrationDuplicateIssuerPolicy().plan(", confirmation)
        self.assertIn("pending.close()", confirmation)

    def test_batch_persists_once_before_updating_the_adapter(self):
        adapter = (APP / "View/AndroidVaultController.kt").read_text(encoding="utf-8")
        method = body(adapter, "internal fun importEntries")
        self.assertEqual(1, method.count("persistence.save("))
        self.assertLess(method.index("persistence.save("), method.index("entries.addDistinctEntries(accepted)"))
        self.assertIn("VaultSession.MutationLock", method)
        self.assertIn("getAutoBackupEncryptedPasswordsEnabled()", method)
        self.assertIn("it.destroy()", method)


if __name__ == "__main__":
    unittest.main()
