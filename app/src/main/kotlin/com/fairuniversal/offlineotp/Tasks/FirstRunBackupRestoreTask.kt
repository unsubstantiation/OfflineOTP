package com.fairuniversal.offlineotp.Tasks

import android.content.Context
import com.fairuniversal.offlineotp.domain.RestoreWorkflow
import com.fairuniversal.offlineotp.Utilities.VaultSession
import android.net.Uri
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.DatabaseHelper
import com.fairuniversal.offlineotp.Utilities.JvmVaultCryptoPrimitives
import com.fairuniversal.offlineotp.Utilities.StorageAccessHelper
import com.fairuniversal.offlineotp.domain.BackupDocumentFailure
import com.fairuniversal.offlineotp.domain.BackupDocumentOpen
import com.fairuniversal.offlineotp.domain.VaultCryptoEngine
import com.fairuniversal.offlineotp.Utilities.InputPolicy
import java.util.ArrayList

/** Decrypts and validates a portable backup before the first vault is created. */
class FirstRunBackupRestoreTask @JvmOverloads constructor(context: Context, private val uri: Uri, backupPassword: String,
                                private val format: String? = null) :
    UiBasedBackgroundTask<FirstRunBackupRestoreTask.Result>(Result(null)) {

    private val applicationContext: Context = context.getApplicationContext()
    private var password: String? = backupPassword

    /** Why a restore produced no entries; the wizard must not call every one of them a bad password. */
    enum class Reason { PASSWORD, FILE, FORMAT, DAMAGED }

    class Result(var entries: ArrayList<Entry>?, val reason: Reason? = null)
    protected override fun onCancellation() { password = null }

    protected override fun doInBackground(): Result {
        val workflow = RestoreWorkflow()
        val ticket = workflow.start(taskGeneration(), true)
        val secret = password.also { password = null } ?: return Result(null, Reason.PASSWORD)
        var bytes: ByteArray? = null
        var entries: ArrayList<Entry>? = null
        var loaded = false
        try {
            if (isCanceled()) return Result(null)
            val data = StorageAccessHelper.loadFile(applicationContext, uri)
            bytes = data
            loaded = true
            if (isCanceled()) return Result(null)
            // One shared reader, the same one the desktop and the iPhone restore with: the file decides
            // its family, and the failure says what went wrong instead of only that something did.
            val opened = shared.open(secret, data, format ?: "auto")
            val document = opened.take()
            if (document == null) return Result(null, reason(opened.failure))
            entries = DatabaseHelper.stringToEntries(document)
            if (!workflow.decoded(ticket, VaultSession.generation(), !isCanceled(), entries.size, entries.toHashSet().size == entries.size)) {
                destroy(entries); entries = null
                return Result(null, Reason.DAMAGED)
            }
            val accepted = entries
            entries = null
            return Result(accepted)
        } catch (_: Exception) {
            entries?.let(::destroy)
            return Result(null, if (loaded) Reason.DAMAGED else Reason.FILE)
        } finally {
            workflow.cancel()
            bytes?.fill(0)
        }
    }

    private fun reason(failure: BackupDocumentFailure?): Reason = when (failure) {
        BackupDocumentFailure.PASSWORD, BackupDocumentFailure.PARAMETERS -> Reason.PASSWORD
        BackupDocumentFailure.FORMAT -> Reason.FORMAT
        else -> Reason.DAMAGED
    }

    private companion object {
        val shared = BackupDocumentOpen(VaultCryptoEngine(JvmVaultCryptoPrimitives))
    }

    protected override fun discardResult(result: Result) { result.entries?.let(::destroy) }

    private fun destroy(entries: ArrayList<Entry>) {
        entries.forEach { it.destroy() }
        entries.clear()
    }
}
