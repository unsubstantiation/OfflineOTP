package com.fairuniversal.offlineotp.Tasks

import android.content.Context
import com.fairuniversal.offlineotp.domain.AutomaticBackupMutex
import com.fairuniversal.offlineotp.domain.PendingBackupLauncher
import com.fairuniversal.offlineotp.domain.PendingBackupLaunchPort
import com.fairuniversal.offlineotp.domain.PendingBackupAvailability
import com.fairuniversal.offlineotp.domain.PendingBackupMode
import com.fairuniversal.offlineotp.domain.PendingBackupTask
import com.fairuniversal.offlineotp.domain.PendingBackupLaunchFailure
import java.util.concurrent.locks.ReentrantLock
import android.util.Log

import androidx.work.ListenableWorker.Result
import androidx.work.Worker
import androidx.work.WorkerParameters

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.DatabaseHelper
import com.fairuniversal.offlineotp.Utilities.LoginBackupPolicy
import com.fairuniversal.offlineotp.Utilities.PendingAutomaticBackup
import com.fairuniversal.offlineotp.Utilities.NotificationHelper
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.VaultReadResult
import com.fairuniversal.offlineotp.Utilities.VaultSession

import java.util.ArrayList
import java.util.function.BooleanSupplier

import javax.crypto.SecretKey

/** WorkManager worker that retries a pending legacy password-encrypted backup. */
open class EncryptedBackupWorker(context: Context, params: WorkerParameters) :
        Worker(context, params) {

    companion object {
        private val TAG = EncryptedBackupWorker::class.java.simpleName
    }

    /** Subclass of [EncryptedBackupTask] that exposes its protected [doInBackground] for synchronous execution. */
    private class BroadcastBackupTask(
        context: Context,
        entries: ArrayList<Entry>,
        password: String?,
        permitted: BooleanSupplier
    ) : EncryptedBackupTask(context, entries, password, null, EncryptedBackupTask.Mode.BROADCAST, permitted) {
        fun run(): BackupTaskResult = doInBackground()
    }

    override fun doWork(): Result {
        val context = getApplicationContext()
        val settings = Settings(context)

        if (isStopped() || !settings.isEncryptedBackupBroadcastEnabled()) return Result.failure()
        // Login-derived credentials are never persisted for a detached worker. Such changes are
        // retried only when the user unlocks the vault with the app password.
        if (LoginBackupPolicy.usesVaultCopy(context) || LoginBackupPolicy.usesLoginPassword(context) || !settings.getAutoBackupEncryptedPasswordsEnabled())
            return Result.failure()
        // Settings may have changed since the broadcast was received, so check again.
        // Never write a backup without a password.
        val password: String? = settings.getBackupPasswordEnc()
        if (password == null || password.isEmpty()) {
            return fail(context, R.string.backup_receiver_no_password_set)
        }
        if (!settings.isBackupLocationSet()) {
            return fail(context, R.string.backup_receiver_no_location_set)
        }
        if (settings.getEncryption() != Constants.EncryptionType.KEYSTORE) {
            return fail(context, R.string.backup_receiver_custom_encryption_failed)
        }

        try {
            val generation: Long
            val entries: ArrayList<Entry>
            val marker: com.fairuniversal.offlineotp.domain.PendingBackupMarker
            synchronized(DatabaseHelper.DatabaseFileLock) {
                if (isStopped() || !settings.isEncryptedBackupBroadcastEnabled()) return Result.failure()
                marker = PendingAutomaticBackup.read(context) ?: return Result.success()
                generation = VaultSession.generation()
                // Never bootstrap a session from the Keystore for detached automation.
                val encryptionKey: SecretKey? = VaultSession.getKey()
                if (encryptionKey == null || !VaultSession.isCurrent(generation)) return Result.failure()
                val loaded = DatabaseHelper.readVault(context, encryptionKey)
                if (loaded !is VaultReadResult.Loaded || encryptionKey == null)
                    return fail(context, R.string.backup_receiver_unexpected_error)
                entries = loaded.takeEntries()
                val digest = try {
                    PendingAutomaticBackup.fingerprint(DatabaseHelper.entriesToString(entries), encryptionKey)
                } catch (error: RuntimeException) {
                    entries.forEach { it.destroy() }
                    throw error
                }
                if (PendingAutomaticBackup.canDropReverted(context, marker, digest)) {
                    entries.forEach { it.destroy() }
                    PendingAutomaticBackup.complete(context, marker.token)
                    return Result.success()
                }
            }
            var result: BackupTaskResult? = null
            var launchFailed = false
            try {
                // Claim/persistence capabilities serialize with vault mutations individually.
                // Never hold MutationLock across synchronous encryption or provider I/O.
                PendingBackupLauncher(object : AutomaticBackupMutex {
                    private val native = ReentrantLock()
                    override fun lock() = native.lock()
                    override fun unlock() = native.unlock()
                }).launch(object : PendingBackupLaunchPort {
                    override fun claim() = PendingAutomaticBackup.claim(context, marker.token)
                    override fun complete() = PendingAutomaticBackup.complete(context, marker.token)
                    override fun release() = PendingAutomaticBackup.release(marker.token)
                    override fun availability() = PendingBackupAvailability(
                        settings.isBackupLocationSet(), VaultSession.getKey() != null,
                        LoginBackupPolicy.usesVaultCopy(context), LoginBackupPolicy.usesLoginPassword(context),
                        settings.getAuthMethod() == Constants.AuthMethod.PASSWORD, false,
                        !isStopped() && VaultSession.isCurrent(generation) &&
                            settings.isEncryptedBackupBroadcastEnabled() && settings.getAutoBackupEncryptedPasswordsEnabled() &&
                            settings.getEncryption() == Constants.EncryptionType.KEYSTORE &&
                            settings.getBackupPasswordEnc() == password)
                    override fun prepare(mode: PendingBackupMode, finished: (Boolean) -> Unit): PendingBackupTask {
                        check(mode == PendingBackupMode.SEPARATE_PASSWORD)
                        val task = BroadcastBackupTask(context, entries, password,
                            BooleanSupplier { !isStopped() && VaultSession.isCurrent(generation) && VaultSession.getKey() != null })
                        return object : PendingBackupTask {
                            override fun start() {
                                try { task.run().also { result = it; finished(it.success) } }
                                finally { finished(false) }
                            }
                            override fun cancel() { task.cancel() }
                        }
                    }
                    override fun failed(reason: PendingBackupLaunchFailure) { launchFailed = true }
                })
            } finally {
                for (entry in entries) entry.destroy()
            }
            if (launchFailed) return fail(context, R.string.backup_receiver_unexpected_error)
            val completed = result ?: return Result.success() // Another launch already owns this marker.

            if (completed.success) {
                NotificationHelper.notify(context, Constants.NotificationChannel.BACKUP_SUCCESS, R.string.backup_receiver_title_backup_success, completed.payload)
                return Result.success()
            }
            if (isStopped()) return Result.failure()
            return fail(context, completed.messageId)
        } catch (e: RuntimeException) {
            Log.e(TAG, "Encrypted backup failed")
            return fail(context, R.string.backup_receiver_unexpected_error)
        }
    }

    /** Shows the failure notification. No retry: a failed backup would most likely fail again. */
    private fun fail(context: Context, messageId: Int): Result {
        val resolvedMessageId = if (messageId != 0) messageId else R.string.backup_receiver_unexpected_error
        NotificationHelper.notify(context, Constants.NotificationChannel.BACKUP_FAILED, R.string.backup_receiver_title_backup_failed, resolvedMessageId)
        return Result.failure()
    }
}
