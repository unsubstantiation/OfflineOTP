package com.fairuniversal.offlineotp.Tasks

import android.content.Context
import android.net.Uri
import com.fairuniversal.offlineotp.domain.AutomaticBackupWorker
import com.fairuniversal.offlineotp.domain.AutomaticBackupPayload
import com.fairuniversal.offlineotp.domain.AutomaticBackupDestination
import com.fairuniversal.offlineotp.domain.AutomaticBackupDocument
import com.fairuniversal.offlineotp.domain.VerifiedAutomaticBackupDestination
import com.fairuniversal.offlineotp.domain.BackupWorkAdmission
import java.util.function.BooleanSupplier

import androidx.documentfile.provider.DocumentFile

import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.AutomaticBackupPruner
import com.fairuniversal.offlineotp.Utilities.BackupHelper
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.StorageAccessHelper
import com.fairuniversal.offlineotp.Utilities.VaultSession

/** Base for backup tasks: resolves the target file, then delegates to [doBackup]. */
abstract class GenericBackupTask(context: Context, uri: Uri?) :
        UiBasedBackgroundTask<BackupTaskResult>(BackupTaskResult.failure(BackupTaskResult.ResultType.BACKUP, R.string.backup_toast_export_failed)) {

    protected val applicationContext: Context = context.getApplicationContext()
    protected val settings: Settings = Settings(applicationContext)
    /** The backup type written (used for the file name and MIME type). */
    protected val type: Constants.BackupType = getBackupType()
    /** Target file; resolved in [doInBackground] when null. */
    protected var uri: Uri? = uri

    /** Picks or creates the target file and then runs [doBackup]. */
    protected override fun doInBackground(): BackupTaskResult {
        var created: DocumentFile? = null
        var success = false
        try {
            if (!canWrite()) return BackupTaskResult.failure(BackupTaskResult.ResultType.BACKUP, R.string.backup_toast_export_failed)
            val fileName: String
            if (uri == null) {
                val backup = BackupHelper.backupFile(applicationContext, settings.getBackupLocation(), type)
                val createdFile = backup.file
                if (createdFile == null) return BackupTaskResult.failure(BackupTaskResult.ResultType.BACKUP, backup.errorMessage)
                created = createdFile
                uri = createdFile.getUri()
                fileName = StorageAccessHelper.getContentFileName(applicationContext, uri)
            } else fileName = StorageAccessHelper.getContentFileName(applicationContext, uri)
            success = canWrite() && doBackup() && canWrite()
            if (success) {
                // Only an automatic export prunes, and only after this one is safely written: the
                // fresh document is part of the kept set, so a failed export can never be the
                // reason an older copy disappears. Best-effort — a provider that refuses to delete
                // must not turn a completed backup into a reported failure.
                if (isAutomatic() && canWrite()) pruneOldAutomaticBackups()
                return BackupTaskResult.success(BackupTaskResult.ResultType.BACKUP, fileName)
            }
            return BackupTaskResult.failure(BackupTaskResult.ResultType.BACKUP, R.string.backup_toast_export_failed)
        } catch (error: RuntimeException) {
            return BackupTaskResult.failure(BackupTaskResult.ResultType.BACKUP, R.string.backup_toast_export_failed)
        } finally {
            if (!success && created != null) {
                try { created.delete() } catch (ignored: RuntimeException) { }
            }
        }
    }

    /**
     * True when this run is an automatic export. Only those prune: a backup the user asked for is
     * theirs, and deleting anything on the strength of it would be a surprise.
     */
    protected open fun isAutomatic(): Boolean = false

    /** Applies the retention setting to the folder; see [AutomaticBackupPruner]. */
    private fun pruneOldAutomaticBackups() {
        try {
            AutomaticBackupPruner.prune(applicationContext, settings, settings.getAutoBackupKeepCount(), BooleanSupplier { canWrite() }, protectedUri = uri)
        } catch (_: RuntimeException) {
            // The backup itself succeeded; retention is a housekeeping step.
        }
    }

    /** Shared materialization/admission/cleanup; Android supplies only bounded provider I/O.
     * Automatic exports require readback before GenericBackupTask can authorize retention. */
    protected fun writePayload(materialize: () -> ByteArray): Boolean = AutomaticBackupWorker().execute(
        object : AutomaticBackupPayload {
            override fun materialize() = materialize.invoke()
            override fun dispose() { /* Task lifecycle owns its detached source and credentials. */ }
        }, destination(), object : BackupWorkAdmission { override fun active() = canWrite() })

    private fun destination(): AutomaticBackupDestination {
        val document = object : AutomaticBackupDocument {
            override fun write(bytes: ByteArray, admission: BackupWorkAdmission): Boolean =
                StorageAccessHelper.saveFile(applicationContext, uri, bytes, BooleanSupplier { admission.active() })
            override fun readBack() = StorageAccessHelper.loadFile(applicationContext, uri)
        }
        if (isAutomatic()) return VerifiedAutomaticBackupDestination(document)
        // A manual export can target a write-only document grant. Do not require read permission.
        return object : AutomaticBackupDestination {
            override fun write(encrypted: ByteArray, admission: BackupWorkAdmission) = document.write(encrypted, admission)
        }
    }

    /** The backup type this task writes (used for the file name and MIME type). */
    protected abstract fun getBackupType(): Constants.BackupType

    /** Writes the backup to [uri] and reports whether it succeeded. */
    protected abstract fun doBackup(): Boolean

    /** Whether the task is still allowed to write (not canceled and vault session unlocked). */
    protected open fun canWrite(): Boolean {
        return !isCanceled() && VaultSession.getKey() != null
    }
}

/** Native lock capability; common backup owners keep all lifetime decisions. */
internal fun backupTaskMutex(): com.fairuniversal.offlineotp.domain.AutomaticBackupMutex =
    object : com.fairuniversal.offlineotp.domain.AutomaticBackupMutex {
        private val native = java.util.concurrent.locks.ReentrantLock()
        override fun lock() = native.lock()
        override fun unlock() = native.unlock()
    }
