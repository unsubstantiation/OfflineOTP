"""Source-level integration guards; cryptography and tasks also have executed host tests."""
from pathlib import Path
import unittest
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
K = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"
CORE_K = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp"


def source(path):
    return (K / path).read_text(encoding="utf-8")


def core_source(path):
    return (CORE_K / path).read_text(encoding="utf-8")


class LoginBackupWiringTest(unittest.TestCase):
    def test_password_only_handoffs_cover_unlock_setup_and_credential_changes(self):
        auth = source("Tasks/AuthenticationTask.kt")
        intro = source("Tasks/FinishIntroTask.kt")
        change = source("Tasks/ChangeCredentialsTask.kt")
        self.assertIn("VaultSession.snapshot() !is SessionState.Unlocking", auth)
        self.assertIn("VaultSession.offerBackupKey(candidate, taskGeneration())", auth)
        self.assertIn("VaultSession.offerBackupKey(candidate, taskGeneration())", intro)
        self.assertIn("VaultSession.replaceBackupKeyWithoutNotification(backupCandidate, epoch)", change)
        self.assertIn("if (replacedBackup) VaultSession.notifyBackupKeyChanged()", change)
        self.assertNotIn("KeyStoreHelper", core_source("Utilities/LoginBackupKey.kt"))
        self.assertNotIn("KeyStoreHelper", source("Tasks/LoginEncryptedBackupTask.kt"))

    def test_change_marker_is_staged_before_save_and_retried_after_unlock(self):
        persistence = source("Utilities/EntryPersistence.kt")
        self.assertIn("if (before == after)", persistence)
        stage = persistence.index("PendingAutomaticBackup.stage(context")
        self.assertGreater(persistence.index("val result = DatabaseHelper.saveVault", stage), stage)
        self.assertIn("PendingAutomaticBackup.rollback(context, stage)", persistence)
        self.assertIn("reportOutcome(backupCallback, TaskOutcome.Value(", persistence)
        self.assertIn("task.setOutcomeCallback { outcome -> reportOutcome(callback, outcome) }", persistence)
        self.assertIn("PendingAutomaticBackup.complete(context, marker.token)", persistence)
        main = read_main_activity()
        self.assertIn("retryPendingAutomaticBackup()", main)
        resume = main[main.index("public override fun onResume()"):main.index("public override fun onPause()")]
        self.assertLess(resume.index("if (inactivityRelockExpired())"), resume.index("retryPendingAutomaticBackup()"))
        self.assertIn("settings.getAutoBackupEncryptedPasswordsEnabled(), backupCallback",
                      source("Utilities/VaultRestoreOperation.kt"))
        self.assertIn("PendingAutomaticBackup.clear(context)", source("Utilities/DatabaseHelper.kt"))
        pending = source("Utilities/PendingAutomaticBackup.kt")
        self.assertIn("PendingBackupOwner(", pending)
        self.assertNotIn("inFlight", pending)
        self.assertIn("fun release(token: String) = owner.release(token)", pending)

    def test_legacy_configuration_is_preserved_and_restore_prompts_for_each_file(self):
        policy = source("Utilities/LoginBackupPolicy.kt")
        backup = source("Activities/BackupActivity.kt")
        restore = backup[backup.index("private fun doRestoreCrypt("):backup.index("private fun doRestoreCryptWithPassword(")]
        self.assertIn("EncryptedRestorePasswordComposeView(", restore)
        self.assertNotIn("getBackupPasswordEnc()", restore)
        manual = backup[backup.index("private fun doBackupCrypt("):backup.index("private fun doBackupCryptWithPassword(")]
        self.assertIn("VaultSnapshotBackupTask(this, uri)", manual)
        self.assertIn("onSnapshot =", manual)
        self.assertNotIn("getBackupPasswordEnc()", manual)
        self.assertNotIn("copyBackupKey()", manual)
        settings = source("Activities/SettingsActivity.kt")
        self.assertIn("AndroidSettingsFlows.of(", settings)
        self.assertIn("flows.dialogFor(key)", settings)

    def test_pre_063_encrypted_restore_option_stays_removed(self):
        backup = source("Activities/BackupActivity.kt")
        # The backup page has no layout of its own any more, so the only place the option could
        # come back is the shared body and the strings.
        self.assertFalse((ROOT / "app/src/main/res/layout/content_backup.xml").exists())
        self.assertNotIn("restoreOldCrypt", backup)
        self.assertNotIn("oldFormat", backup)
        for strings in (ROOT / "app/src/main/res").glob("values*/strings_backup.xml"):
            self.assertNotIn("backup_check_restore_old", strings.read_text(encoding="utf-8"), str(strings))

        self.assertNotIn("oldFormat", source("Tasks/EncryptedRestoreTask.kt"))
        self.assertNotIn("oldFormat", core_source("Utilities/EncryptedBackupCodec.kt"))
        desktop = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop"
        coordinator = (desktop / "control/BackupCoordinator.kt").read_text(encoding="utf-8")
        self.assertNotIn("oldFormat", coordinator)

    def test_automatic_backups_need_a_pending_change_and_a_live_lease(self):
        launcher = source("Utilities/EntryPersistence.kt")
        self.assertIn("val marker = PendingAutomaticBackup.read(context) ?: return", launcher)
        self.assertIn("PendingAutomaticBackup.claim(context, marker.token)", launcher)
        task = source("Tasks/LoginEncryptedBackupTask.kt")
        self.assertIn("VaultSession.isBackupCurrent(lease)", task)
        self.assertIn("VaultSession.addBackupChangeListener(backupChanged)", task)


if __name__ == "__main__":
    unittest.main()
