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
        self.assertIn("settings.getAuthMethod() != Constants.AuthMethod.PASSWORD", auth)
        self.assertIn("VaultSession.snapshot() !is SessionState.Unlocking", auth)
        self.assertIn("VaultSession.offerBackupKey(candidate, taskGeneration())", auth)
        self.assertIn("authMethod == Constants.AuthMethod.PASSWORD", intro)
        self.assertIn("VaultSession.offerBackupKey(candidate, taskGeneration())", intro)
        self.assertIn("newAuthMethod == Constants.AuthMethod.PASSWORD", change)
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
        self.assertIn("prefs.contains(key)", policy)
        self.assertIn("settings_key_backup_password_enc", policy)
        self.assertIn("settings_key_backup_password)", policy)
        self.assertIn("legacy.isNullOrEmpty() && oldPlain.isNullOrEmpty()", policy)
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
        self.assertIn("AndroidBackupSourceSettings.flow(", settings)
        adapter = source("ui/AndroidBackupSourceSettings.kt")
        self.assertIn("settings_dialog_msg_remove_old_backup_password", adapter)
        self.assertIn("settings.hasLegacyBackupPassword(context)", adapter)
        self.assertIn("applyBackupPasswordSource(context, useLogin = true, removeLegacy = removeLegacy)", adapter)
        common = (ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/BackupSourceFlow.kt").read_text()
        self.assertIn("stage = BackupSourceStage.REMOVE_LEGACY", common)
        self.assertIn("persist(BackupPasswordSource.VAULT_PASSWORD, removeLegacy = true)", common)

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

    def test_broadcasts_cannot_create_a_snapshot_without_a_pending_change(self):
        receiver = source("Receivers/EncryptedBackupBroadcastReceiver.kt")
        self.assertLess(receiver.index("PendingAutomaticBackup.read(context) != null"),
                        receiver.index("enqueueUniqueWork("))
        worker = source("Tasks/EncryptedBackupWorker.kt")
        self.assertIn("PendingAutomaticBackup.read(context) ?: return Result.success()", worker)
        self.assertIn("PendingAutomaticBackup.claim(context, marker.token)", worker)
        task = source("Tasks/LoginEncryptedBackupTask.kt")
        self.assertIn("VaultSession.isBackupCurrent(lease)", task)
        self.assertIn("VaultSession.addBackupChangeListener(backupChanged)", task)


if __name__ == "__main__":
    unittest.main()
