package com.fairuniversal.offlineotp.Tasks

import android.content.Context

import com.fairuniversal.offlineotp.Utilities.DatabaseHelper
import com.fairuniversal.offlineotp.Utilities.LoginBackupKey
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.VaultCommitDecision
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.Utilities.VaultWriteResult

import javax.crypto.SecretKey

/** Re-encrypts the vault under a new password. */
open class ChangeCredentialsTask(context: Context, private val oldKey: SecretKey, private val password: String) :
        UiBasedBackgroundTask<ChangeCredentialsTask.Result>() {

    private val context: Context = context.getApplicationContext()
    private val settings: Settings = Settings(this.context)

    protected override fun doInBackground(): Result {
        var backupCandidate: LoginBackupKey? = null
        try {
            if (isCanceled() || VaultSession.getKey() !== oldKey) return Result(null)
            val credentials = DatabaseHelper.provisionPassword(password)
            try { backupCandidate = LoginBackupKey.derive(password) } catch (_: Exception) { }
            val epoch = VaultSession.generation()
            var replacedBackup = false
            val result = synchronized(DatabaseHelper.DatabaseFileLock) {
                if (isCanceled() || VaultSession.getKey() !== oldKey) return Result(null)
                // Read under the outgoing key: the replacement record is committed with the vault.
                val backupPassword = settings.getBackupPasswordEnc()
                val backupRecord = if (backupPassword.isEmpty()) null
                    else settings.sealBackupPassword(credentials.key, backupPassword)
                val write = DatabaseHelper.changeVaultEncryption(context, oldKey, credentials, false, null) { id ->
                    if (isCanceled() || !VaultSession.isCurrent(epoch)) VaultCommitDecision.CANCELED
                    else VaultCommitDecision.fromCommit(settings.commitVaultSettings(id, false, backupRecord))
                }
                val success = write is VaultWriteResult.Saved
                if (success) replacedBackup = VaultSession.replaceBackupKeyWithoutNotification(backupCandidate, epoch)
                Result(if (success) credentials.key else null)
            }
            // Task cancellation takes its own callback lock. Notify after the vault lock is free;
            // the revision was already invalidated inside the transaction.
            if (replacedBackup) VaultSession.notifyBackupKeyChanged()
            return result
        } catch (_: Exception) {
            return Result(null)
        } finally {
            backupCandidate?.close()
        }
    }

    /** The key of the re-encrypted vault, or null when nothing changed. */
    open class Result(@JvmField val newEncryptionKey: SecretKey?)
}
