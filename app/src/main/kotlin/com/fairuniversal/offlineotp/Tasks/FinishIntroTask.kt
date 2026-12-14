package com.fairuniversal.offlineotp.Tasks

import android.content.Context
import com.fairuniversal.offlineotp.ui.portable.FirstRunRestoreExecution
import com.fairuniversal.offlineotp.ui.portable.FirstRunRestoreExecutionPort
import com.fairuniversal.offlineotp.ui.portable.FirstRunRestoreDecoded

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.DatabaseHelper
import com.fairuniversal.offlineotp.Utilities.EncryptionHelper
import com.fairuniversal.offlineotp.Utilities.KeyStoreHelper
import com.fairuniversal.offlineotp.Utilities.LoginBackupKey
import com.fairuniversal.offlineotp.Utilities.PendingAutomaticBackup
import com.fairuniversal.offlineotp.Utilities.RestoredEntries
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.VaultCommitDecision
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.Utilities.VaultWriteResult

import javax.crypto.SecretKey

/** Persists the choices made in the intro screen and derives the initial encryption key. */
open class FinishIntroTask(context: Context, private val encryptionType: Constants.EncryptionType,
                           private val authMethod: Constants.AuthMethod, private val password: String?,
                           private val androidSyncEnabled: Boolean,
                           private val initialEntries: ArrayList<Entry>? = null) :
        UiBasedBackgroundTask<FinishIntroTask.Result>(Result(false, null)) {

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
        var prepared: Settings.PreparedCredentials? = null
        try {
            // New vaults always have portable password recovery. Device-only legacy vaults remain readable.
            if (encryptionType != Constants.EncryptionType.PASSWORD || authMethod != Constants.AuthMethod.PASSWORD)
                return Result(false, null, taskGeneration())
            if (isCanceled() || !DatabaseHelper.canInitialize(settingsContext)) return Result(false, null, taskGeneration())
            if (authMethod == Constants.AuthMethod.PASSWORD) prepared = settings.prepareAuthCredentials(password)
            if (encryptionType == Constants.EncryptionType.PASSWORD && prepared == null) return Result(false, null, taskGeneration())
            val key: SecretKey? = if (encryptionType == Constants.EncryptionType.PASSWORD)
                EncryptionHelper.generateSymmetricKey(prepared?.key ?: return Result(false, null, taskGeneration()))
            else KeyStoreHelper.createEncryptionKey(settingsContext)
            if (key == null) return Result(false, null, taskGeneration())
            val credentials = prepared
            val header = if (encryptionType == Constants.EncryptionType.PASSWORD) credentials?.containerHeader() else null
            if (isCanceled() || !VaultSession.isCurrent(taskGeneration()) || !DatabaseHelper.canInitialize(settingsContext))
                return Result(false, null, taskGeneration())
            val write = DatabaseHelper.changeVaultEncryptionWithContainer(settingsContext, null, key, true, initialEntries, header) { id ->
                if (isCanceled() || !VaultSession.isCurrent(taskGeneration())) VaultCommitDecision.CANCELED
                else VaultCommitDecision.fromCommit(settings.commitVaultSettings(id, encryptionType, authMethod, credentials, true))
            }
            val success = write is VaultWriteResult.Saved
            if (success) try { PendingAutomaticBackup.clear(settingsContext) } catch (_: RuntimeException) { }
            if (success && authMethod == Constants.AuthMethod.PASSWORD && password != null && !isCanceled()) {
                try {
                    LoginBackupKey.derive(password).use { candidate ->
                        if (!isCanceled()) VaultSession.offerBackupKey(candidate, taskGeneration())
                    }
                } catch (_: Exception) {
                    // Setup remains valid; password-based automatic backups require a later unlock.
                }
            }
            return Result(success, if (success) key.getEncoded() else null, taskGeneration())
        } catch (error: Exception) {
            return Result(false, null, taskGeneration())
        } finally {
            prepared?.destroy()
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
