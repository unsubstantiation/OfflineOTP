package com.fairuniversal.offlineotp.Tasks

import android.content.Context
import com.fairuniversal.offlineotp.ui.portable.FirstRunRestoreExecution
import com.fairuniversal.offlineotp.ui.portable.FirstRunRestoreExecutionPort
import com.fairuniversal.offlineotp.ui.portable.FirstRunRestoreDecoded

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.DatabaseHelper
import com.fairuniversal.offlineotp.Utilities.LoginBackupKey
import com.fairuniversal.offlineotp.Utilities.PendingAutomaticBackup
import com.fairuniversal.offlineotp.Utilities.RestoredEntries
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.VaultCommitDecision
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.Utilities.VaultWriteResult


/** Creates the first vault, empty or from a restored backup, under the chosen password. */
open class FinishIntroTask(context: Context, private val password: String,
                           private val initialEntries: ArrayList<Entry>? = null) :
        UiBasedBackgroundTask<FinishIntroTask.Result>() {

    private val settings: Settings
    private val settingsContext: Context

    init {
        val applicationContext = context.getApplicationContext()
        settings = Settings(applicationContext)
        settingsContext = applicationContext
    }

    protected override fun doInBackground(): Result {
        val entries = initialEntries ?: return provisionVault()
        var result: Result? = null
        FirstRunRestoreExecution().execute(object : FirstRunRestoreExecutionPort {
            override fun generation() = VaultSession.generation()
            override fun permitted() = !isCanceled() && VaultSession.isCurrent(taskGeneration())
            override fun destinationEmpty() = DatabaseHelper.canInitialize(settingsContext)
            override fun decode(): FirstRunRestoreDecoded {
                RestoredEntries.show(entries)
                return FirstRunRestoreDecoded(entries.size, entries.toHashSet().size == entries.size)
            }
            override fun install(): Boolean {
                result = provisionVault()
                return result?.saveSuccessful == true
            }
            override fun releaseDecoded() { entries.forEach { it.destroy() }; entries.clear() }
        })
        return result ?: Result(false, null, taskGeneration())
    }

    /** Native key derivation and atomic storage commit; the common executor owns restore ordering. */
    private fun provisionVault(): Result {
        try {
            if (isCanceled() || !DatabaseHelper.canInitialize(settingsContext)) return Result(false, null, taskGeneration())
            val credentials = DatabaseHelper.provisionPassword(password)
            if (isCanceled() || !VaultSession.isCurrent(taskGeneration()) || !DatabaseHelper.canInitialize(settingsContext))
                return Result(false, null, taskGeneration())
            val write = DatabaseHelper.changeVaultEncryption(settingsContext, null, credentials, true, initialEntries) { id ->
                if (isCanceled() || !VaultSession.isCurrent(taskGeneration())) VaultCommitDecision.CANCELED
                else VaultCommitDecision.fromCommit(settings.commitVaultSettings(id, true))
            }
            val success = write is VaultWriteResult.Saved
            if (success) try { PendingAutomaticBackup.clear(settingsContext) } catch (_: RuntimeException) { }
            if (success && !isCanceled()) {
                try {
                    LoginBackupKey.derive(password).use { candidate ->
                        if (!isCanceled()) VaultSession.offerBackupKey(candidate, taskGeneration())
                    }
                } catch (_: Exception) {
                    // Setup remains valid; password-based automatic backups require a later unlock.
                }
            }
            return Result(success, if (success) credentials.key.getEncoded() else null, taskGeneration())
        } catch (_: Exception) {
            return Result(false, null, taskGeneration())
        }
    }

    protected override fun discardResult(result: Result) {
        result.encryptionKey?.fill(0.toByte())
    }

    /** Whether the initial setup was saved, plus the new encryption key. */
    open class Result(saveSuccessful: Boolean, encryptionKey: ByteArray?, generation: Long) {
        @JvmField val generation: Long = generation
        @JvmField val saveSuccessful: Boolean = saveSuccessful
        @JvmField val encryptionKey: ByteArray? = encryptionKey

        constructor(saveSuccessful: Boolean, encryptionKey: ByteArray?) :
                this(saveSuccessful, encryptionKey, VaultSession.generation())
    }
}
