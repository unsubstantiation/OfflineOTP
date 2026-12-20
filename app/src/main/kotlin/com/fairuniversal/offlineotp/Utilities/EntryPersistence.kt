package com.fairuniversal.offlineotp.Utilities

import android.content.Context
import com.fairuniversal.offlineotp.domain.PendingBackupLauncher
import com.fairuniversal.offlineotp.domain.PendingBackupLaunchPort
import com.fairuniversal.offlineotp.domain.PendingBackupAvailability
import com.fairuniversal.offlineotp.domain.PendingBackupMode
import com.fairuniversal.offlineotp.domain.PendingBackupTask
import com.fairuniversal.offlineotp.domain.PendingBackupLaunchFailure
import com.fairuniversal.offlineotp.domain.AutomaticBackupMutex
import java.util.concurrent.locks.ReentrantLock
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Tasks.BackupTaskResult
import com.fairuniversal.offlineotp.Tasks.EncryptedBackupTask
import com.fairuniversal.offlineotp.Tasks.LoginEncryptedBackupTask
import com.fairuniversal.offlineotp.Tasks.TaskFailure
import com.fairuniversal.offlineotp.Tasks.TaskOutcome
import com.fairuniversal.offlineotp.Tasks.UiBasedBackgroundTask
import java.util.ArrayList
import com.fairuniversal.offlineotp.domain.BackupTaskCompletion
import com.fairuniversal.offlineotp.Tasks.backupTaskMutex
import java.util.function.BooleanSupplier
import javax.crypto.SecretKey
import com.fairuniversal.offlineotp.domain.PersistenceReadFailure
import com.fairuniversal.offlineotp.domain.PersistenceWriteFailure

/** Session-authorized entry I/O and change-triggered automatic backups. */
class EntryPersistence(context: Context) {
    private val context: Context = context.getApplicationContext()
    private val settings: Settings = Settings(this.context)

    private fun authorized(key: SecretKey?): Boolean = key != null && VaultSession.getKey() === key

    fun load(key: SecretKey?): VaultReadResult = synchronized(VaultSession.MutationLock) {
        if (!authorized(key)) return@synchronized VaultReadResult.Unavailable(PersistenceReadFailure.MISSING_KEY)
        DatabaseHelper.readVault(context, key!!)
    }

    fun save(entries: ArrayList<Entry>?, key: SecretKey?, autoBackup: Boolean,
            backupCallback: UiBasedBackgroundTask.OutcomeCallback<BackupTaskResult>?): VaultWriteResult {
        synchronized(VaultSession.MutationLock) {
            if (!authorized(key)) return VaultWriteResult.Rejected(PersistenceWriteFailure.MISSING_KEY)
            if (entries == null) return VaultWriteResult.Rejected(PersistenceWriteFailure.INVALID_INPUT)
            if (!autoBackup || !settings.getAutoBackupEncryptedPasswordsEnabled())
                return DatabaseHelper.saveVault(context, entries, key!!)

            // Compare canonical entry data rather than randomized vault ciphertext. If the vault
            // cannot be read, the existing save path will refuse without creating a snapshot.
            val loaded = DatabaseHelper.readVault(context, key!!)
            if (loaded !is VaultReadResult.Loaded) return DatabaseHelper.saveVault(context, entries, key)
            val oldEntries = loaded.takeEntries()
            val before: String
            val after: String
            try {
                before = DatabaseHelper.entriesToString(oldEntries)
                after = DatabaseHelper.entriesToString(entries)
            } catch (_: RuntimeException) {
                return VaultWriteResult.Rejected(PersistenceWriteFailure.INVALID_INPUT)
            } finally {
                oldEntries.forEach { it.destroy() }
            }
            if (before == after) {
                retryPending(key, backupCallback)
                return VaultWriteResult.Saved
            }

            // Mark before the atomic vault write. On a crash the keyed digest distinguishes a
            // committed change from an interrupted write that left the old vault untouched.
            val stage = try {
                PendingAutomaticBackup.stage(context, PendingAutomaticBackup.fingerprint(before, key))
            } catch (_: RuntimeException) {
                // Do not block the vault write, but never claim an automatic backup was scheduled.
                reportFailure(backupCallback)
                return DatabaseHelper.saveVault(context, entries, key)
            }
            val result = DatabaseHelper.saveVault(context, entries, key)
            if (result !is VaultWriteResult.Saved) {
                if (result is VaultWriteResult.Rejected) {
                    try { PendingAutomaticBackup.rollback(context, stage) } catch (_: RuntimeException) { }
                }
                return result
            }
            if (!stage.durable) reportOutcome(backupCallback, TaskOutcome.Value(
                BackupTaskResult.failure(BackupTaskResult.ResultType.BACKUP, R.string.backup_toast_auto_retry_not_saved)))
            schedule(entries, stage.marker, backupCallback)
            return result
        }
    }

    /** Retry a committed but unfinished change after the next password/session unlock. */
    fun retryPending(key: SecretKey?, callback: UiBasedBackgroundTask.OutcomeCallback<BackupTaskResult>?) {
        synchronized(VaultSession.MutationLock) {
            try {
                if (!authorized(key) || !settings.getAutoBackupEncryptedPasswordsEnabled()) return
                val marker = PendingAutomaticBackup.read(context) ?: return
                val loaded = DatabaseHelper.readVault(context, key!!)
                if (loaded !is VaultReadResult.Loaded) return
                val entries = loaded.takeEntries()
                try {
                    val digest = PendingAutomaticBackup.fingerprint(DatabaseHelper.entriesToString(entries), key)
                    if (PendingAutomaticBackup.canDropReverted(context, marker, digest)) {
                        PendingAutomaticBackup.complete(context, marker.token)
                        return
                    }
                    schedule(entries, marker, callback)
                } finally {
                    entries.forEach { it.destroy() }
                }
            } catch (_: RuntimeException) {
                reportFailure(callback)
            }
        }
    }

    private fun reportFailure(callback: UiBasedBackgroundTask.OutcomeCallback<BackupTaskResult>?) {
        reportOutcome(callback, TaskOutcome.Failure(TaskFailure.UNEXPECTED_EXCEPTION))
    }

    /** A UI notification must never change the result of a vault write or interrupt retry cleanup. */
    private fun reportOutcome(callback: UiBasedBackgroundTask.OutcomeCallback<BackupTaskResult>?,
                              outcome: TaskOutcome<BackupTaskResult>) {
        try { callback?.onOutcome(outcome) } catch (_: RuntimeException) { }
    }

    private fun schedule(entries: ArrayList<Entry>, marker: com.fairuniversal.offlineotp.domain.PendingBackupMarker,
                         callback: UiBasedBackgroundTask.OutcomeCallback<BackupTaskResult>?) {
        val launcher = PendingBackupLauncher(object : AutomaticBackupMutex {
            private val native = ReentrantLock()
            override fun lock() = native.lock()
            override fun unlock() = native.unlock()
        })
        launcher.launch(object : PendingBackupLaunchPort {
            override fun claim() = PendingAutomaticBackup.claim(context, marker.token)
            override fun complete() = PendingAutomaticBackup.complete(context, marker.token)
            override fun release() = PendingAutomaticBackup.release(marker.token)
            override fun availability(): PendingBackupAvailability {
                val copy = LoginBackupPolicy.usesVaultCopy(context)
                val login = LoginBackupPolicy.usesLoginPassword(context)
                val passwordAuth = settings.getAuthMethod() == Constants.AuthMethod.PASSWORD
                val folder = settings.isBackupLocationSet()
                val key = if (!copy && login && passwordAuth && folder) VaultSession.copyBackupKey() else null
                val available = key != null
                key?.close()
                return PendingBackupAvailability(folder, VaultSession.getKey() != null, copy, login,
                    passwordAuth, available, !copy && !login && settings.getBackupPasswordEnc().isNotEmpty())
            }
            override fun prepare(mode: PendingBackupMode, finished: (Boolean) -> Unit): PendingBackupTask {
                val task = when (mode) {
                    PendingBackupMode.VAULT_COPY -> TrackedSnapshotBackupTask(context, finished)
                    PendingBackupMode.LOGIN_KEY -> {
                        val lease = checkNotNull(VaultSession.copyBackupKey())
                        try { LoginEncryptedBackupTask(context, entries, lease, finished) }
                        catch (failure: Exception) { lease.close(); throw failure }
                    }
                    PendingBackupMode.SEPARATE_PASSWORD ->
                        TrackedLegacyBackupTask(context, entries, settings.getBackupPasswordEnc(), finished)
                }
                return object : PendingBackupTask {
                    override fun start() {
                        // Always install a callback so the platform task releases its listener.
                        task.setOutcomeCallback { outcome -> reportOutcome(callback, outcome) }
                        task.execute()
                    }
                    override fun cancel() { task.cancel() }
                }
            }
            override fun failed(reason: PendingBackupLaunchFailure) {
                if (reason == PendingBackupLaunchFailure.AWAITING_PASSWORD) reportOutcome(callback, TaskOutcome.Value(
                    BackupTaskResult.failure(BackupTaskResult.ResultType.BACKUP, R.string.backup_toast_wait_password)))
                else reportFailure(callback)
            }
        })
    }

    /** Saved-file copies use the same durable retry marker, never entry/password export inputs. */
    private class TrackedSnapshotBackupTask(context: Context, private val onFinished: (Boolean) -> Unit) :
        com.fairuniversal.offlineotp.Tasks.VaultSnapshotBackupTask(context, null) {
        private val configuredLocation = if (settings.isBackupLocationSet()) settings.getBackupLocation() else null
        private val completion = BackupTaskCompletion(backupTaskMutex(), onFinished)
        override fun isAutomatic(): Boolean = true
        override fun canWrite(): Boolean = super.canWrite() && LoginBackupPolicy.usesVaultCopy(applicationContext) &&
            settings.getAutoBackupEncryptedPasswordsEnabled() && configuredLocation != null &&
            settings.isBackupLocationSet() && configuredLocation == settings.getBackupLocation()
        override fun onCancellation() { completion.cancelled() }
        override fun doInBackground(): BackupTaskResult {
            completion.started()
            return try { super.doInBackground().also { completion.finish(it.success) } } finally { completion.finish(false) }
        }
    }

    /** Preserves the existing separate-password path for users who have not opted into login backups. */
    private class TrackedLegacyBackupTask(context: Context, entries: ArrayList<Entry>, password: String,
                                          private val onFinished: (Boolean) -> Unit) :
        EncryptedBackupTask(context, entries, password, null, Mode.AUTO_EDIT, BooleanSupplier { true }) {
        private val completion = BackupTaskCompletion(backupTaskMutex(), onFinished)
        override fun onCancellation() {
            super.onCancellation()
            completion.cancelled()
        }
        override fun doInBackground(): BackupTaskResult {
            completion.started()
            return try {
                val result = super.doInBackground()
                completion.finish(result.success)
                result
            } finally {
                completion.finish(false)
            }
        }
    }
}
