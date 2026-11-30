package com.fairuniversal.offlineotp

import android.content.Context
import com.fairuniversal.offlineotp.Utilities.AppPreferences
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Tasks.ChangeCredentialsTask
import com.fairuniversal.offlineotp.Tasks.FinishIntroTask
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.DatabaseHelper
import com.fairuniversal.offlineotp.Utilities.EncryptionHelper
import com.fairuniversal.offlineotp.Utilities.EncryptedBackupHeader
import com.fairuniversal.offlineotp.Utilities.EntryPersistence
import com.fairuniversal.offlineotp.Utilities.LoginBackupKey
import com.fairuniversal.offlineotp.Utilities.PendingAutomaticBackup
import com.fairuniversal.offlineotp.Utilities.SessionCommandResult
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.VaultCommitDecision
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.Utilities.VaultWriteResult

/** Uses a disposable password vault and real private-file writes; no SAF provider is simulated. */
@RunWith(AndroidJUnit4::class)
class AutomaticBackupDeviceTest {
    @Test
    fun separatePasswordRecordsRequireTheUnlockedVaultKeyAndSurviveFailedRecovery() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        DeviceTestSupport.finishActivities(); VaultSession.lock()
        assumeTrue("refusing to alter an existing vault", DatabaseHelper.canInitialize(context))
        DeviceTestSupport.freshPreferences(context)
        val settings = Settings(context)
        val raw = ByteArray(32) { 7 }
        try {
            assertFalse(settings.setBackupPassword("backup-test-password"))
            VaultSession.open(javax.crypto.spec.SecretKeySpec(raw, "AES"))
            assertTrue(settings.setBackupPassword("backup-test-password"))
            val prefs = AppPreferences.getDefaultSharedPreferences(context)
            val name = context.getString(R.string.settings_key_backup_password_enc)
            val record = prefs.getString(name, "")!!
            assertTrue(record.startsWith("vault-abp1:")); assertFalse(record.contains("backup-test-password"))
            assertEquals("backup-test-password", Settings(context).getBackupPasswordEnc())
            VaultSession.lock(); assertEquals("", Settings(context).getBackupPasswordEnc())
            VaultSession.open(javax.crypto.spec.SecretKeySpec(ByteArray(32) { 8 }, "AES"))
            assertEquals("", Settings(context).getBackupPasswordEnc())
            assertEquals(record, prefs.getString(name, ""))
            VaultSession.lock(); VaultSession.open(javax.crypto.spec.SecretKeySpec(raw, "AES"))
            assertEquals("backup-test-password", Settings(context).getBackupPasswordEnc())
        } finally { raw.fill(0); VaultSession.lock(); DeviceTestSupport.freshPreferences(context) }
    }

    @Test
    fun onlyCommittedChangesLeaveARetryMarker() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        DeviceTestSupport.finishActivities()
        VaultSession.lock()
        assumeTrue("refusing to overwrite an existing vault", DatabaseHelper.canInitialize(context))
        DeviceTestSupport.freshPreferences(context)
        val settings = Settings(context)
        val prepared = settings.prepareAuthCredentials(PASSWORD)
        val key = EncryptionHelper.generateSymmetricKey(prepared.key)
        val entry = Entry("otpauth://hotp/alice?secret=JBSWY3DPEHPK3PXP&issuer=Example&counter=1")
        try {
            assertTrue(DatabaseHelper.changeVaultEncryption(context, null, key, true) { id ->
                VaultCommitDecision.fromCommit(settings.commitVaultSettings(id,
                    Constants.EncryptionType.PASSWORD, Constants.AuthMethod.PASSWORD, prepared, true))
            } is VaultWriteResult.Saved)
            val generation = VaultSession.beginUnlock().generation
            LoginBackupKey.derive(PASSWORD).use { candidate ->
                assertTrue(VaultSession.offerBackupKey(candidate, generation))
            }
            assertTrue(VaultSession.activate(key, generation) is SessionCommandResult.Applied)
            AppPreferences.getDefaultSharedPreferences(context).edit()
                .putString(context.getString(R.string.settings_key_auto_backup_password_enc), "all_edits")
                .putBoolean(context.getString(R.string.settings_key_auto_backup_use_login), true)
                .commit()
            val persistence = EntryPersistence(context)
            val empty = arrayListOf<Entry>()
            assertTrue(persistence.save(empty, key, true, null) is VaultWriteResult.Saved)
            assertNull("an unchanged vault must not create a retry marker", PendingAutomaticBackup.read(context))

            // Without a selected folder the write succeeds, but the snapshot remains pending.
            val entries = arrayListOf(entry)
            assertTrue(persistence.save(entries, key, true, null) is VaultWriteResult.Saved)
            val marker = PendingAutomaticBackup.read(context)
            assertNotNull("a committed unbacked change needs a retry marker", marker)
            assertTrue(persistence.save(entries, key, true, null) is VaultWriteResult.Saved)
            assertEquals("a no-op save must not create a new pending change", marker,
                PendingAutomaticBackup.read(context))

            entry.setCounter(2)
            assertTrue(persistence.save(entries, key, true, null) is VaultWriteResult.Saved)
            assertFalse("a HOTP counter change must replace the pending revision",
                marker == PendingAutomaticBackup.read(context))
            VaultSession.lock()
            assertTrue(persistence.save(entries, key, true, null) is VaultWriteResult.Rejected)
            assertNotNull("locking must not lose the pending retry", PendingAutomaticBackup.read(context))
            val reopened = VaultSession.beginUnlock().generation
            LoginBackupKey.derive(PASSWORD).use { assertTrue(VaultSession.offerBackupKey(it, reopened)) }
            assertTrue(VaultSession.activate(key, reopened) is SessionCommandResult.Applied)
            persistence.retryPending(key, null)
            assertNotNull("retry without a destination must remain pending", PendingAutomaticBackup.read(context))
            assertTrue(persistence.save(empty, key, true, null) is VaultWriteResult.Saved)
            persistence.retryPending(key, null)
            assertNull("a vault restored to its pre-change content should not need a retry", PendingAutomaticBackup.read(context))
        } finally {
            prepared.destroy()
            entry.destroy()
            VaultSession.lock()
            DatabaseHelper.wipeDatabase(context)
            DeviceTestSupport.wipePreferences(context)
        }
    }

    @Test
    fun olderOverlappingSnapshotCannotSuppressRetryOfRevertedVault() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        DeviceTestSupport.finishActivities()
        VaultSession.lock()
        assumeTrue("refusing to overwrite an existing vault", DatabaseHelper.canInitialize(context))
        DeviceTestSupport.freshPreferences(context)
        val settings = Settings(context)
        val prepared = settings.prepareAuthCredentials(PASSWORD)
        val key = EncryptionHelper.generateSymmetricKey(prepared.key)
        try {
            assertTrue(DatabaseHelper.changeVaultEncryption(context, null, key, true) { id ->
                VaultCommitDecision.fromCommit(settings.commitVaultSettings(id,
                    Constants.EncryptionType.PASSWORD, Constants.AuthMethod.PASSWORD, prepared, true))
            } is VaultWriteResult.Saved)
            val generation = VaultSession.beginUnlock().generation
            LoginBackupKey.derive(PASSWORD).use { assertTrue(VaultSession.offerBackupKey(it, generation)) }
            assertTrue(VaultSession.activate(key, generation) is SessionCommandResult.Applied)
            AppPreferences.getDefaultSharedPreferences(context).edit()
                .putString(context.getString(R.string.settings_key_auto_backup_password_enc), "all_edits")
                .putBoolean(context.getString(R.string.settings_key_auto_backup_use_login), true)
                .commit()
            val before = PendingAutomaticBackup.fingerprint(DatabaseHelper.entriesToString(arrayListOf()), key)
            val older = PendingAutomaticBackup.stage(context, before).marker
            assertTrue(PendingAutomaticBackup.claim(context, older.token))
            val newer = PendingAutomaticBackup.stage(context, "a different pre-change digest").marker
            val persistence = EntryPersistence(context)
            // The vault has reverted, but the older snapshot may still complete after this retry.
            persistence.retryPending(key, null)
            assertEquals(newer.token, PendingAutomaticBackup.read(context)?.token)
            PendingAutomaticBackup.complete(context, older.token) // Simulate successful older export.
            PendingAutomaticBackup.release(older.token)
            assertNull(PendingAutomaticBackup.read(context)?.before)
            persistence.retryPending(key, null) // No destination: retry must remain pending.
            assertEquals(newer.token, PendingAutomaticBackup.read(context)?.token)
        } finally {
            prepared.destroy()
            VaultSession.lock()
            DatabaseHelper.wipeDatabase(context)
            DeviceTestSupport.wipePreferences(context)
        }
    }

    @Test
    fun setupAndPasswordChangesReplaceTheBackupKeyWithoutBreakingOldFiles() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        DeviceTestSupport.finishActivities()
        VaultSession.lock()
        assumeTrue("refusing to overwrite an existing vault", DatabaseHelper.canInitialize(context))
        DeviceTestSupport.freshPreferences(context)
        try {
            val setup = object : FinishIntroTask(context, Constants.EncryptionType.PASSWORD,
                Constants.AuthMethod.PASSWORD, PASSWORD, false) {
                fun runNow(): FinishIntroTask.Result = doInBackground()
            }.runNow()
            assertTrue("password setup failed", setup.saveSuccessful)
            val vaultKey = EncryptionHelper.generateSymmetricKey(requireNotNull(setup.encryptionKey))
            assertTrue(VaultSession.activate(vaultKey, setup.generation) is SessionCommandResult.Applied)
            setup.encryptionKey?.fill(0)
            val oldLease = requireNotNull(VaultSession.copyBackupKey())
            val oldFrame = oldLease.key.encrypt("[]".toByteArray())
            val changed = object : ChangeCredentialsTask(context, Constants.EncryptionType.PASSWORD,
                vaultKey, Constants.AuthMethod.PASSWORD, NEW_PASSWORD) {
                fun runNow(): ChangeCredentialsTask.Result = doInBackground()
            }.runNow()
            assertTrue("password change failed", changed.success)
            assertFalse("old backup lease survived a password change", VaultSession.isBackupCurrent(oldLease))
            oldLease.close()
            assertTrue(VaultSession.activate(requireNotNull(changed.newEncryptionKey), VaultSession.generation())
                is SessionCommandResult.Applied)
            val newLease = requireNotNull(VaultSession.copyBackupKey())
            val newFrame = newLease.key.encrypt("[]".toByteArray())
            newLease.close()
            for ((frame, password) in listOf(oldFrame to PASSWORD, newFrame to NEW_PASSWORD)) {
                val header = EncryptedBackupHeader.parse(frame)
                val backupKey = header.deriveKey(password)
                assertEquals("[]", String(EncryptionHelper.decrypt(backupKey, header.getEncrypted())))
            }
        } finally {
            VaultSession.lock()
            DatabaseHelper.wipeDatabase(context)
            DeviceTestSupport.wipePreferences(context)
        }
    }

    /** Real Binder/descriptor I/O, not a fake ContentResolver. No user vault or preferences. */
    @Test fun automaticProviderReadbackFailuresAndCancellationCannotReportSuccess() {
        val instrumentation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
        val target = instrumentation.targetContext
        val tests = instrumentation.context
        // Use app resources with test-APK preferences/cache: retention must never see a user's folder.
        val isolated = object : android.content.ContextWrapper(target) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String, mode: Int) = tests.getSharedPreferences("provider-probe-" + name, mode)
            override fun getCacheDir() = tests.getCacheDir()
        }
        val uri = android.net.Uri.parse("content://${tests.getPackageName()}.backup-probe/document/probe-automatic")
        val resolver = target.getContentResolver()
        fun command(name: String) = requireNotNull(resolver.call(uri, name, null, null))
        try {
            for (mode in listOf("success", "deny-read", "corrupt-read", "cancel", "manual")) {
                command("reset")
                if (mode == "deny-read" || mode == "corrupt-read") command(mode)
                if (mode == "manual") command("deny-read")
                val payload = byteArrayOf(7, 8, 9)
                val task = object : com.fairuniversal.offlineotp.Tasks.GenericBackupTask(isolated, uri) {
                    override fun getBackupType() = Constants.BackupType.ENCRYPTED
                    override fun isAutomatic() = mode != "manual"
                    override fun canWrite(): Boolean = mode != "cancel" || command("stats").getInt("writes", 0) == 0
                    override fun doBackup() = writePayload { payload }
                    fun runProbe() = doInBackground()
                }
                try {
                    val result = task.runProbe()
                    assertEquals("unexpected provider result for $mode", mode == "success" || mode == "manual", result.success)
                    assertTrue("worker retained ciphertext for $mode", payload.all { it == 0.toByte() })
                    val stats = command("stats")
                    assertEquals(1, stats.getInt("writes", 0))
                    assertEquals(if (mode == "cancel" || mode == "manual") 0 else 1, stats.getInt("reads", 0))
                } finally { task.cancel() }
            }
        } finally { command("reset") }
    }

    private companion object {
        const val PASSWORD = "correct horse battery staple"
        const val NEW_PASSWORD = "a different strong passphrase"
    }
}
