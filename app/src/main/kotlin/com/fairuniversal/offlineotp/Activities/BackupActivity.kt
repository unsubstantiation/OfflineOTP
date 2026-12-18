package com.fairuniversal.offlineotp.Activities

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View



import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Tasks.BackupTaskResult
import com.fairuniversal.offlineotp.Tasks.EncryptedBackupTask
import com.fairuniversal.offlineotp.Tasks.EncryptedRestoreTask
import com.fairuniversal.offlineotp.Tasks.TaskFailure
import com.fairuniversal.offlineotp.Tasks.TaskOutcome
import com.fairuniversal.offlineotp.Tasks.UiBasedBackgroundTask
import com.fairuniversal.offlineotp.Utilities.BackupHelper
import com.fairuniversal.offlineotp.Utilities.BackupScreenOffPolicy
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.DatabaseHelper
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.StorageAccessHelper
import com.fairuniversal.offlineotp.Utilities.VaultReadResult
import com.fairuniversal.offlineotp.Utilities.VaultRestoreOperation
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.ui.host.BiometricEnableComposeView
import com.fairuniversal.offlineotp.ui.host.VaultPageComposeView
import com.fairuniversal.offlineotp.ui.AndroidVaultStrings
import com.fairuniversal.offlineotp.ui.vault.VaultSecondaryPage
import com.fairuniversal.offlineotp.ui.portable.BackupOverviewSnapshot
import com.fairuniversal.offlineotp.ui.portable.BackupOverviewProjection
import com.fairuniversal.offlineotp.ui.portable.BackupTaskKind
import com.fairuniversal.offlineotp.ui.portable.BackupTaskRoute
import com.fairuniversal.offlineotp.ui.portable.BackupTaskPresentation
import com.fairuniversal.offlineotp.ui.portable.VaultPageBody
import com.fairuniversal.offlineotp.ui.AndroidBackupDialogStrings
import com.fairuniversal.offlineotp.ui.host.ComposeDialogHost
import com.fairuniversal.offlineotp.ui.portable.BackupExportAuthority
import com.fairuniversal.offlineotp.ui.portable.EncryptedBackupExportFailure
import com.fairuniversal.offlineotp.ui.portable.EncryptedBackupExportFlow
import com.fairuniversal.offlineotp.ui.portable.EncryptedBackupExportPhase
import com.fairuniversal.offlineotp.ui.portable.RestorePreviewFlow
import com.fairuniversal.offlineotp.ui.portable.RestorePreviewAuthority
import com.fairuniversal.offlineotp.ui.vault.VaultStrings
import com.fairuniversal.offlineotp.ui.host.TimedNotice
import com.fairuniversal.offlineotp.ui.vault.VaultTool
import com.fairuniversal.offlineotp.ui.host.EncryptedExportComposeView
import com.fairuniversal.offlineotp.ui.host.EncryptedRestorePasswordComposeView

import java.util.ArrayList
import java.util.function.BooleanSupplier

import javax.crypto.SecretKey

/** Backup and restore screen for password-encrypted backups. */
open class BackupActivity : BackgroundTaskActivity<BackupTaskResult>() {
    private var backupType: Constants.BackupType = Constants.BackupType.ENCRYPTED
    private var encryptionKey: SecretKey? = null
    private var restoreOperation: VaultRestoreOperation? = null


    private var backupOverview: VaultPageComposeView? = null
    private var backupEnabled = false
    private var restoreEnabled = false
    private var backupWarning: String? = null
    private var replaceExisting = false
    private var activePasswordDialog: ComposeDialogHost? = null
    private var pendingRestoreDocument: String? = null
    private var pendingRestoreWorkflow: RestorePreviewFlow? = null

    private var reload = false
    private var allowExit = true
    private var pendingPickerRequestCode: Int? = null
    private var lockedWhilePicker = false
    private var pendingResumeRequestCode: Int? = null
    private var pendingResumeUri: Uri? = null
    private var pendingResumeReplace = false
    private var activeActionRequestCode: Int? = null
    private var activeActionUri: Uri? = null
    private var activeActionReplace = false
    private var waitingForPassword = false

    /**
     * One encrypted export's lifecycle, from the save-picker result to the terminal task outcome.
     *
     * The phases, the single-use rule and the generation check are the desktop's now
     * (`EncryptedBackupExportFlow`); this Activity supplies only the authority, which is the same
     * question it already asks before every native call — the finish flag, this Activity's key, and
     * that the key is the live session's. Drive it as the desktop does: `begin` before the password
     * form can reenter, `prepared` before the task starts, `complete` at the terminal outcome, and
     * `close` on any abandonment. The flow never authorizes a write by itself; the task's own
     * currency checks are unchanged.
     */
    private var encryptedExport: EncryptedBackupExportFlow? = null
    private val encryptedExportAuthority = object : BackupExportAuthority {
        override fun generation(): Long = VaultSession.generation()
        override fun authorized(): Boolean = canOperate()
    }

    private var currentTask: BackupTaskResult.ResultType = BackupTaskResult.ResultType.NONE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        pendingPickerRequestCode = savedInstanceState?.getInt(STATE_PENDING_PICKER_REQUEST, INVALID_REQUEST_CODE)
            ?.takeIf { it != INVALID_REQUEST_CODE }
        lockedWhilePicker = savedInstanceState?.getBoolean(STATE_LOCKED_WHILE_PICKER, false) == true
        if (pendingPickerRequestCode != null && VaultSession.getKey() == null) lockedWhilePicker = true
        if (savedInstanceState != null) {
            pendingResumeRequestCode = savedInstanceState.getInt(STATE_PENDING_RESUME_REQUEST, INVALID_REQUEST_CODE)
                .takeIf { it != INVALID_REQUEST_CODE }
            pendingResumeUri = savedInstanceState.getParcelable(STATE_PENDING_RESUME_URI)
            pendingResumeReplace = savedInstanceState.getBoolean(STATE_PENDING_RESUME_REPLACE, false)
            activeActionRequestCode = savedInstanceState.getInt(STATE_ACTIVE_ACTION, INVALID_REQUEST_CODE)
                .takeIf { it != INVALID_REQUEST_CODE }
            activeActionUri = savedInstanceState.getParcelable(STATE_ACTIVE_URI)
            activeActionReplace = savedInstanceState.getBoolean(STATE_ACTIVE_REPLACE, false)
            waitingForPassword = savedInstanceState.getBoolean(STATE_WAITING_FOR_PASSWORD, false)
            reload = savedInstanceState.getBoolean(STATE_RELOAD, false)
            replaceExisting = savedInstanceState.getBoolean(STATE_REPLACE_MODE, false)
            savedInstanceState.getString(STATE_CURRENT_TASK)?.let { savedTask ->
                currentTask = try {
                    BackupTaskResult.ResultType.valueOf(savedTask)
                } catch (_: IllegalArgumentException) {
                    BackupTaskResult.ResultType.NONE
                }
            }
        } else {
            pendingResumeRequestCode = getIntent()?.getIntExtra(Constants.EXTRA_BACKUP_PENDING_ACTION, INVALID_REQUEST_CODE)
                ?.takeIf { it != INVALID_REQUEST_CODE }
            pendingResumeUri = getIntent()?.data
            pendingResumeReplace = getIntent()?.getBooleanExtra(Constants.EXTRA_BACKUP_PENDING_REPLACE, false) == true
        }
        if (waitingForPassword && pendingResumeRequestCode == null) {
            pendingResumeRequestCode = activeActionRequestCode
            pendingResumeUri = activeActionUri
            pendingResumeReplace = activeActionReplace
        }
        if (VaultSession.getKey() == null && pendingPickerRequestCode == null &&
            activeActionRequestCode != null && activeActionUri != null) {
            forwardDeferredAction(activeActionRequestCode!!, activeActionUri, activeActionReplace)
            return
        }

        setTitle(R.string.backup_activity_title)

        encryptionKey = VaultSession.getKey()
        if (encryptionKey == null && !(lockedWhilePicker && pendingPickerRequestCode != null)) {
            finish()
            return
        }
        if (encryptionKey != null) restoreOperation = VaultRestoreOperation(this)

        val requestedTool = if (savedInstanceState == null) requestedVaultTool() else null
        if (encryptionKey != null) {
            setupBackupType(Constants.BackupType.ENCRYPTED)
        } else {
            backupWarning = getString(R.string.backup_desc_vault_locked_picker)
            backupEnabled = false
            restoreEnabled = false
        }

        val overviewGeneration = VaultSession.generation()
        val overview = VaultPageComposeView(this, VaultPageBody.BACKUPS, { key ->
            if (VaultSession.isCurrent(overviewGeneration)) dispatchBackupOverviewAction(key)
        })
        pageNavigation.open(VaultSecondaryPage.BACKUPS)
        overview.onBack = { pageNavigation.close(); onSupportNavigateUp() }
        backupOverview = overview
        // The shared page is this activity's whole content: no stub layout, no toolbar to hide.
        setContentView(overview)
        publishBackupOverview()
        if (encryptionKey != null) tryResumePendingPickerAction()
        if (requestedTool != null && pendingPickerRequestCode == null && pendingResumeRequestCode == null && canOperate()) {
            // A shortcut opens the normal picker; all password checks remain in
            // the existing result path.
            when (requestedTool) {
                Constants.INTENT_BACKUP_OPEN_DOCUMENT_CRYPT -> chooseRestoreSource(requestedTool)
                Constants.INTENT_BACKUP_SAVE_DOCUMENT_CRYPT -> showSaveFileSelector(
                    Constants.BACKUP_MIMETYPE_CRYPT, Constants.BackupType.ENCRYPTED, requestedTool)
            }
        }
    }

    /** The shared page/back state machine, the same one the desktop workspace runs. */
    private val pageNavigation = com.fairuniversal.offlineotp.ui.vault.VaultPageNavigation()

    /** Non-secret projection of the existing engine/provider state into the shared page. */
    private fun publishBackupOverview() {
        val view = backupOverview ?: return
        val ready = canOperate() && allowExit && pendingPickerRequestCode == null
        val words = AndroidVaultStrings.of(this)
        val locale = com.fairuniversal.offlineotp.ui.AndroidLocale.of(this)
        val groups = BackupOverviewProjection.groups(
            BackupOverviewSnapshot(ready, backupEnabled, restoreEnabled, HANDED_OFF_TOOLS),
            locale, { key -> pageLabel(key, words) })
        view.render(
            groups = groups,
            warning = backupWarning.orEmpty(),
            busy = !allowExit,
            locale = locale
        )
    }

    /** Localized words only; capability, row ordering and grouping belong to common code. */
    private fun pageLabel(key: String, words: VaultStrings): String {
        val tool = VaultTool.valueOf(key)
        return when (tool) {
            // The page's own two actions keep the words this screen has always used — translated
            // in every locale — rather than the tools bar's longer "Export encrypted backup…".
            VaultTool.EXPORT_ENCRYPTED -> getString(R.string.backup_button_backup)
            VaultTool.RESTORE_ENCRYPTED -> getString(R.string.backup_button_restore)
            // The tools entry carries its stored state in the label, as it does in the tools bar.
            VaultTool.BACKUP_TIMESTAMP -> AndroidVaultStrings.backupTimestamp(
                this, (settings ?: Settings(this)).getIsAppendingDateTimeToBackups()
            )
            else -> tool.label(words)
        }
    }

    /** Revalidate current session/availability rather than trusting a previously displayed frame. */
    private fun dispatchBackupOverviewAction(key: String) {
        if (!canOperate() || !allowExit || pendingPickerRequestCode != null) return
        when (key) {
            VaultTool.EXPORT_ENCRYPTED.name -> if (backupEnabled) when (backupType) {
                Constants.BackupType.ENCRYPTED -> showSaveFileSelector(Constants.BACKUP_MIMETYPE_CRYPT,
                    Constants.BackupType.ENCRYPTED, Constants.INTENT_BACKUP_SAVE_DOCUMENT_CRYPT)
                Constants.BackupType.UNAVAILABLE -> Unit
            }
            VaultTool.RESTORE_ENCRYPTED.name -> if (restoreEnabled) when (backupType) {
                Constants.BackupType.ENCRYPTED -> chooseRestoreSource(Constants.INTENT_BACKUP_OPEN_DOCUMENT_CRYPT)
                Constants.BackupType.UNAVAILABLE -> Unit
            }
            in HANDED_OFF_TOOLS -> handOffToVaultScreen(key)
        }
        publishBackupOverview()
    }

    /**
     * Finishes the page and asks the vault screen to run a row whose flow still lives there.
     *
     * The transfers' pickers, dialogs and preferences are the vault screen's, and duplicating them
     * here would be a second implementation of each. The row's key travels with the session
     * generation the page was drawn for, so a result that outlives its session is refused rather
     * than run against a different vault.
     */
    private fun handOffToVaultScreen(key: String) {
        clearActiveAction()
        clearPendingResumeAction(discardCreatedDocument = true)
        setResult(RESULT_OK, backupPageToolHandOff(key, reload))
        finish()
    }

    private fun requestedVaultTool(): Int? {
        val request = getIntent() ?: return null
        val generation = request.getStringExtra(Constants.EXTRA_VAULT_TOOL_GENERATION)?.toLongOrNull() ?: return null
        if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null || isFinishing()) return null
        return request.getIntExtra(Constants.EXTRA_VAULT_TOOL_ACTION, INVALID_REQUEST_CODE)
            .takeIf { backupTypeForPickerRequest(it) != null }
    }

    /** Password-encrypted backups are the sole manual backup format. */
    private fun setupBackupType(type: Constants.BackupType) {
        backupType = type
        backupWarning = null
        backupEnabled = type == Constants.BackupType.ENCRYPTED
        restoreEnabled = backupEnabled
        publishBackupOverview()
    }

    private fun setActiveAction(requestCode: Int, uri: Uri, replace: Boolean) {
        activeActionRequestCode = requestCode
        activeActionUri = uri
        activeActionReplace = replace
        waitingForPassword = false
    }

    private fun clearActiveAction() {
        encryptedExport?.close()
        encryptedExport = null
        pendingRestoreDocument = null
        pendingRestoreWorkflow?.close(); pendingRestoreWorkflow = null
        activeActionRequestCode = null
        activeActionUri = null
        activeActionReplace = false
        waitingForPassword = false
    }

    private fun clearPendingResumeAction(discardCreatedDocument: Boolean) {
        val requestCode = pendingResumeRequestCode
        val uri = pendingResumeUri
        if (discardCreatedDocument && requestCode != null && isSaveDocumentRequest(requestCode))
            StorageAccessHelper.deleteContentFile(this, uri)
        pendingResumeRequestCode = null
        pendingResumeUri = null
        pendingResumeReplace = false
    }

    /** A CREATE_DOCUMENT result is a newly created file, so remove it when its backup is canceled. */
    private fun discardActiveBackupDocument() {
        val requestCode = activeActionRequestCode
        val uri = activeActionUri
        if (requestCode != null && isSaveDocumentRequest(requestCode))
            StorageAccessHelper.deleteContentFile(this, uri)
        if (requestCode == pendingResumeRequestCode && uri == pendingResumeUri)
            clearPendingResumeAction(discardCreatedDocument = false)
        clearActiveAction()
    }

    private fun backupTypeForPickerRequest(requestCode: Int): Constants.BackupType? = when (requestCode) {
        Constants.INTENT_BACKUP_OPEN_DOCUMENT_CRYPT,
        Constants.INTENT_BACKUP_SAVE_DOCUMENT_CRYPT -> Constants.BackupType.ENCRYPTED
        else -> null
    }

    private fun tryResumePendingPickerAction() {
        val requestCode = pendingResumeRequestCode ?: return
        if (!canOperate()) return
        val uri = pendingResumeUri
        if (uri == null || uri.getScheme() != "content") {
            pendingResumeRequestCode = null
            pendingResumeUri = null
            completedBackupNotice = if (requestCode == Constants.INTENT_BACKUP_SAVE_DOCUMENT_CRYPT) "export_failed" else "import_failed"
            finishWithResult()
            return
        }
        val replace = pendingResumeReplace
        setActiveAction(requestCode, uri, replace)
        replaceExisting = replace
        pendingResumeRequestCode = null
        pendingResumeUri = null
        pendingResumeReplace = false
        when (requestCode) {
            Constants.INTENT_BACKUP_OPEN_DOCUMENT_CRYPT -> doRestoreCrypt(uri)
            Constants.INTENT_BACKUP_SAVE_DOCUMENT_CRYPT -> doBackupCrypt(uri)
            else -> {
                discardActiveBackupDocument()
                showBackupFeedback(R.string.backup_toast_import_failed)
            }
        }
    }

    private fun isSaveDocumentRequest(requestCode: Int): Boolean =
        requestCode == Constants.INTENT_BACKUP_SAVE_DOCUMENT_CRYPT

    private fun retainSelectedUriPermission(result: Intent?, uri: Uri?) {
        if (result == null || uri == null || uri.getScheme() != "content") return
        val persistable = Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        val resultFlags = result.getFlags()
        if (resultFlags and persistable == 0) return
        val readWrite = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val takeFlags = resultFlags and readWrite
        try {
            getContentResolver().takePersistableUriPermission(uri, takeFlags)
        } catch (_: RuntimeException) {
            // ACTION_GET_CONTENT providers need not grant persistable access; the live app grant
            // still covers the same-package continuation while the process remains alive.
        }
    }

    private fun forwardLockedPickerResult(requestCode: Int, resultCode: Int, result: Intent?) {
        val uri = if (resultCode == RESULT_OK) result?.data else null
        if (uri != null && uri.getScheme() == "content") retainSelectedUriPermission(result, uri)
        forwardDeferredAction(requestCode, uri, replaceExisting)
    }

    private fun forwardDeferredAction(requestCode: Int, uri: Uri?, replace: Boolean) {
        val data = Intent().putExtra("reload", reload)
        if (uri != null && uri.getScheme() == "content") {
            data.data = uri
            data.putExtra(Constants.EXTRA_BACKUP_PENDING_ACTION, requestCode)
            data.putExtra(Constants.EXTRA_BACKUP_PENDING_REPLACE, replace)
        }
        clearActiveAction()
        clearPendingResumeAction(discardCreatedDocument = false)
        setResult(RESULT_OK, data)
        finish()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_PENDING_PICKER_REQUEST, pendingPickerRequestCode ?: INVALID_REQUEST_CODE)
        outState.putBoolean(STATE_LOCKED_WHILE_PICKER, lockedWhilePicker)
        outState.putInt(STATE_PENDING_RESUME_REQUEST, pendingResumeRequestCode ?: INVALID_REQUEST_CODE)
        outState.putParcelable(STATE_PENDING_RESUME_URI, pendingResumeUri)
        outState.putBoolean(STATE_PENDING_RESUME_REPLACE, pendingResumeReplace)
        outState.putInt(STATE_ACTIVE_ACTION, activeActionRequestCode ?: INVALID_REQUEST_CODE)
        outState.putParcelable(STATE_ACTIVE_URI, activeActionUri)
        outState.putBoolean(STATE_ACTIVE_REPLACE, activeActionReplace)
        outState.putBoolean(STATE_WAITING_FOR_PASSWORD, waitingForPassword)
        outState.putBoolean(STATE_RELOAD, reload)
        outState.putBoolean(STATE_REPLACE_MODE, replaceExisting)
        outState.putString(STATE_CURRENT_TASK, currentTask.name)
    }

    private var completedBackupNotice: String? = null

    /** Finishes the activity, reporting to MainActivity whether entries had to be reloaded. */
    fun finishWithResult() {
        clearActiveAction()
        clearPendingResumeAction(discardCreatedDocument = true)
        val data = Intent()
        data.putExtra("reload", reload)
        if (canOperate()) completedBackupNotice?.let {
            data.putExtra("backup_feedback_kind", it)
            data.putExtra("backup_feedback_generation", VaultSession.generation().toString())
        }
        completedBackupNotice = null
        setResult(RESULT_OK, data)
        finish()
    }

    override fun onSupportNavigateUp(): Boolean {
        if (allowExit) {
            discardActiveBackupDocument()
            finishWithResult()
        }

        return true
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (dismissComposeDialogOnBack()) return
        if (allowExit) {
            discardActiveBackupDocument()
            finishWithResult()
            super.onBackPressed()
        }
    }

    public override fun onDestroy() {
        encryptedExport?.close()
        encryptedExport = null
        pendingRestoreDocument = null
        pendingRestoreWorkflow?.close(); pendingRestoreWorkflow = null
        clearBackupFeedback()
        backupOverview?.clear()
        backupOverview = null
        activePasswordDialog?.dismiss()
        activePasswordDialog = null
        encryptionKey = null
        super.onDestroy()
    }

    override fun requiresVaultSession(): Boolean =
        !(lockedWhilePicker && pendingPickerRequestCode != null)

    override fun onVaultLocked() {
        pendingRestoreDocument = null
        pendingRestoreWorkflow?.close(); pendingRestoreWorkflow = null
        completedBackupNotice = null
        clearBackupFeedback()
        backupOverview?.clear(getString(R.string.backup_desc_vault_locked_picker))
        encryptionKey = null
        waitingForPassword = false
        activePasswordDialog?.dismiss()
        activePasswordDialog = null
        cancelBackgroundTask()
        if (pendingPickerRequestCode != null) {
            // Keep only the pending request code while the external picker finishes. The URI and
            // action are handed to MainActivity, which re-authenticates before restarting work.
            lockedWhilePicker = true
            backupWarning = getString(R.string.backup_desc_vault_locked_picker)
            backupEnabled = false
            restoreEnabled = false
            return
        }
        val activeCode = activeActionRequestCode
        val activeUri = activeActionUri
        if (activeCode != null && activeUri != null) {
            // A password dialog or in-flight task can also be interrupted by
            // a relock. Resume the same file only after MainActivity authenticates again.
            forwardDeferredAction(activeCode, activeUri, activeActionReplace)
            return
        }
        val resumeCode = pendingResumeRequestCode
        val resumeUri = pendingResumeUri
        if (resumeCode != null && resumeUri != null) {
            forwardDeferredAction(resumeCode, resumeUri, pendingResumeReplace)
            return
        }
        finish()
    }

    private fun canOperate(): Boolean {
        return !isFinishing() && encryptionKey != null && VaultSession.getKey() === encryptionKey
    }

    private val feedbackTimer = TimedNotice()

    private fun clearBackupFeedback() {
        feedbackTimer.clear()
    }

    private fun showBackupFeedback(message: Int) = showBackupFeedback(getString(message))

    private fun showBackupFeedback(message: String) {
        if (!canOperate()) return
        val page = backupOverview ?: return
        feedbackTimer.show(page, message)
    }

    private fun taskKind(type: BackupTaskResult.ResultType): BackupTaskKind = when (type) {
        BackupTaskResult.ResultType.BACKUP -> BackupTaskKind.EXPORT
        BackupTaskResult.ResultType.RESTORE -> BackupTaskKind.RESTORE
        BackupTaskResult.ResultType.NONE -> BackupTaskKind.NONE
    }

    override fun onTaskFailure(error: TaskFailure) {
        val route = BackupTaskPresentation.failed(taskKind(currentTask), activeActionRequestCode?.let(::isSaveDocumentRequest) == true)
        discardActiveBackupDocument()
        showBackupFeedback(if (route == BackupTaskRoute.EXPORT_FAILED) R.string.backup_toast_export_failed
            else R.string.backup_toast_import_failed)
    }

    private fun readOwnedEntries(): ArrayList<Entry> {
        val result = DatabaseHelper.readVault(this, encryptionKey)
        if (result !is VaultReadResult.Loaded)
            throw IllegalStateException("Vault unavailable")
        return result.takeEntries()
    }

    override fun onTaskResult(result: BackupTaskResult) {
        if (!canOperate()) return
        // The terminal outcome belongs to the export the flow admitted. The routing below stays with
        // `BackupTaskPresentation`: the flow states the phase, it does not choose the message.
        if (result.resultType == BackupTaskResult.ResultType.BACKUP) {
            encryptedExport?.let { flow ->
                encryptedExport = null
                flow.complete(encryptedExportAuthority,
                    if (result.success) null else EncryptedBackupExportFailure.EXPORT)
                flow.close()
            }
        }
        when (BackupTaskPresentation.complete(taskKind(result.resultType), result.success, result.payload != null)) {
            BackupTaskRoute.IGNORE -> Unit
            BackupTaskRoute.EXPORT_SAVED -> {
                // Never forward arbitrary task/provider payloads through Activity results.
                completedBackupNotice = "export_success"
                finishWithResult()
            }
            BackupTaskRoute.EXPORT_FAILED -> {
                discardActiveBackupDocument()
                showBackupFeedback(result.messageId.takeIf { it != 0 } ?: R.string.backup_toast_export_failed)
            }
            BackupTaskRoute.RESTORE_PREVIEW -> previewRestore(requireNotNull(result.payload), true)
            BackupTaskRoute.RESTORE_FAILED -> {
                clearActiveAction()
                showBackupFeedback(result.messageId.takeIf { !result.success && it != 0 } ?: R.string.backup_toast_import_failed)
            }
        }
    }

    override fun setupUiForTaskState(running: Boolean) {
        val controls = BackupTaskPresentation.progress(taskKind(currentTask), running) ?: return
        allowExit = controls.allowExit
        backupEnabled = controls.exportEnabled
        restoreEnabled = controls.restoreEnabled
        publishBackupOverview()
    }

    /** Starts a task and remembers which progress indicator belongs to it. */
    protected fun startBackgroundTask(task: UiBasedBackgroundTask<BackupTaskResult>, type: BackupTaskResult.ResultType) {
        currentTask = type
        startBackgroundTask(task)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, intent: Intent?) {
        try {
            super.onActivityResult(requestCode, resultCode, intent)

            if (pendingPickerRequestCode == requestCode) {
                pendingPickerRequestCode = null
                val selectedUri = if (resultCode == RESULT_OK) intent?.data else null
                retainSelectedUriPermission(intent, selectedUri)
                if (lockedWhilePicker || !canOperate()) {
                    forwardLockedPickerResult(requestCode, resultCode, intent)
                    return
                }
                lockedWhilePicker = false
                if (resultCode == RESULT_OK && selectedUri?.getScheme() != "content") {
                    showBackupFeedback(if (isSaveDocumentRequest(requestCode))
                        R.string.backup_toast_file_creation_failed else R.string.backup_toast_import_failed)
                    return
                }
                if (selectedUri != null) setActiveAction(requestCode, selectedUri, replaceExisting)
            }

            if (requestCode == Constants.INTENT_BACKUP_OPEN_DOCUMENT_CRYPT && resultCode == RESULT_OK) {
                if (intent != null) {
                    doRestoreCrypt(intent.data)
                }
            } else if (requestCode == Constants.INTENT_BACKUP_SAVE_DOCUMENT_CRYPT && resultCode == RESULT_OK) {
                if (intent != null) {
                    doBackupCrypt(intent.data)
                }
            }
        } finally { publishBackupOverview() }
    }

    /* Generic functions for all backup/restore options */

    /** Source selection is read-only. Merge/replace consent belongs to the validated preview. */
    private fun chooseRestoreSource(requestCode: Int) {
        if (!canOperate() || !allowExit) return
        if (requestCode != Constants.INTENT_BACKUP_OPEN_DOCUMENT_CRYPT) return
        replaceExisting = false
        showOpenFileSelector(requestCode)
    }

    private fun showOpenFileSelector(intentId: Int) {
        try {
            val openDocument = Intent(Intent.ACTION_OPEN_DOCUMENT)
            openDocument.addCategory(Intent.CATEGORY_OPENABLE)
            openDocument.setType("*/*")
            openDocument.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            pendingPickerRequestCode = intentId
            publishBackupOverview()

            try {
                startActivityForResult(openDocument, intentId)
                return
            } catch (_: ActivityNotFoundException) {
                // No matching picker; fall through to ACTION_GET_CONTENT.
            } catch (_: SecurityException) {
                // The profile may block the picker; fall through to ACTION_GET_CONTENT.
            }

            val getContent = Intent(Intent.ACTION_GET_CONTENT)
            getContent.addCategory(Intent.CATEGORY_OPENABLE)
            getContent.setType("*/*")
            getContent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            try {
                startActivityForResult(getContent, intentId)
            } catch (_: ActivityNotFoundException) {
                pendingPickerRequestCode = null
                showBackupFeedback(R.string.backup_toast_file_selection_failed)
            } catch (_: SecurityException) {
                pendingPickerRequestCode = null
                showBackupFeedback(R.string.backup_toast_file_selection_failed)
            }
        } finally { publishBackupOverview() }
    }

    /** Uses the system file picker, or backs up straight to the configured location when "ask" is off. */
    private fun showSaveFileSelector(mimeType: String, backupType: Constants.BackupType, intentId: Int) {
        try {
            if (settings!!.getBackupAsk()) {
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
                intent.addCategory(Intent.CATEGORY_OPENABLE)
                intent.setType(mimeType)
                intent.putExtra(Intent.EXTRA_TITLE, BackupHelper.backupFilename(this, backupType))
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                pendingPickerRequestCode = intentId
                publishBackupOverview()
                try {
                    startActivityForResult(intent, intentId)
                } catch (error: ActivityNotFoundException) {
                    pendingPickerRequestCode = null
                    // Some Work Profiles / custom ROMs have no ACTION_CREATE_DOCUMENT handler.
                    showBackupFeedback(R.string.backup_toast_file_selection_failed)
                } catch (error: SecurityException) {
                    pendingPickerRequestCode = null
                    showBackupFeedback(R.string.backup_toast_file_selection_failed)
                }
            } else {
                if (settings!!.isBackupLocationSet()) {
                    if (intentId == Constants.INTENT_BACKUP_SAVE_DOCUMENT_CRYPT) {
                        doBackupCrypt(null)
                    }
                } else {
                    showBackupFeedback(R.string.backup_toast_no_location)
                }
            }
        } finally { publishBackupOverview() }
    }

    /** A decrypted result is read-only until the shared preview is explicitly confirmed. */
    private fun previewRestore(text: String, finish: Boolean) {
        if (!canOperate()) return
        pendingRestoreWorkflow?.close()
        val workflow = RestorePreviewFlow(VaultSession.generation())
        val authority = object : RestorePreviewAuthority {
            override fun generation() = VaultSession.generation()
            override fun authorized() = canOperate()
        }
        val ticket = workflow.beginDocumentRead(authority)
        if (ticket == 0L) { workflow.close(); return }
        val decoded = try { DatabaseHelper.stringToEntries(text) } catch (_: Exception) { null }
        val accepted = try { decoded != null && workflow.decoded(ticket, authority,
            decoded.size, decoded.toHashSet().size == decoded.size) }
            finally { decoded?.forEach { it.destroy() }; decoded?.clear() }
        if (!accepted) { workflow.close(); clearActiveAction(); showBackupFeedback(R.string.backup_toast_import_failed); return }
        pendingRestoreDocument = text; pendingRestoreWorkflow = workflow
        var dialog: EncryptedRestorePasswordComposeView? = null
        // The decoded preview uses the same common restore surface/mode disclosure as desktop.
        dialog = EncryptedRestorePasswordComposeView(this, onDecode = {},
            previewCount = workflow.count, strings = AndroidBackupDialogStrings.of(this), onConfirm = { replace ->
                if (pendingRestoreWorkflow === workflow && workflow.beginInstall(authority, replace, workflow.count ?: 0)) {
                    val document = pendingRestoreDocument
                    pendingRestoreDocument = null; pendingRestoreWorkflow = null
                    dialog?.dismiss(); if (activePasswordDialog === dialog) activePasswordDialog = null
                    replaceExisting = workflow.replace
                    try {
                        val saved = document != null && restoreEntries(document, finish)
                        if (!workflow.complete(authority, saved) || !saved) clearActiveAction()
                    } finally { workflow.close() }
                } else if (pendingRestoreWorkflow === workflow) {
                    clearActiveAction()
                    dialog?.dismiss(); if (activePasswordDialog === dialog) activePasswordDialog = null
                }
            }, onDismiss = {
                if (pendingRestoreWorkflow === workflow) clearActiveAction()
                dialog?.dismiss(); if (activePasswordDialog === dialog) activePasswordDialog = null
            })
        activePasswordDialog?.dismiss(); activePasswordDialog = dialog
        dialog.show()
    }

    /** Adds the restored entries (replacing the current ones if selected) and saves the database. */
    private fun restoreEntries(text: String, finish: Boolean): Boolean {
        if (!canOperate()) return false
        val app = getApplicationContext()
        val callback = UiBasedBackgroundTask.OutcomeCallback<BackupTaskResult> { outcome ->
            val notice = com.fairuniversal.offlineotp.ui.AndroidBackupFeedback.completion(app, outcome, showSuccess = false)
            if (notice != null) com.fairuniversal.offlineotp.Utilities.NotificationHelper.notify(app,
                Constants.NotificationChannel.BACKUP_FAILED, R.string.backup_receiver_title_backup_failed, notice.message)
        }
        val result = restoreOperation!!.restore(text, replaceExisting,
            encryptionKey, VaultSession.generation(), BooleanSupplier { canOperate() }, callback)
        if (result == VaultRestoreOperation.Result.SAVED) {
            reload = true
            completedBackupNotice = "import_success"
            if (finish) finishWithResult()
            return true
        }
        if (result == VaultRestoreOperation.Result.EMPTY_IMPORT)
            showBackupFeedback(R.string.backup_toast_import_no_entries)
        else if (result == VaultRestoreOperation.Result.SAVE_FAILED
            || result == VaultRestoreOperation.Result.SESSION_REVOKED
            || result == VaultRestoreOperation.Result.RECOVERY_REQUIRED)
            showBackupFeedback(R.string.backup_toast_import_save_failed)
        else
            showBackupFeedback(R.string.backup_toast_import_failed)
        return false
    }

    /* Encrypted backup functions */

    private fun doRestoreCrypt(uri: Uri?) {
        if (!canOperate()) return
        // Every file may have a different historical password, including after a password change.
        waitingForPassword = true
        activePasswordDialog?.dismiss()
        var passwordSubmitted = false
        var pwDialog: EncryptedRestorePasswordComposeView? = null
        val closeDialog = {
            val h = pwDialog
            if (activePasswordDialog === h) activePasswordDialog = null
            h?.dismiss()
            Unit
        }
        pwDialog = EncryptedRestorePasswordComposeView(
            activity = this,
            decodeDescription = getString(R.string.backup_label_crypt),
            strings = AndroidBackupDialogStrings.of(this),
            onDecode = { newPassword ->
                passwordSubmitted = true
                waitingForPassword = false
                closeDialog()
                doRestoreCryptWithPassword(uri, newPassword)
            },
            onDismiss = closeDialog,
            onDecodeSelected = { password, format ->
                if (activePasswordDialog === pwDialog && canOperate()) {
                    passwordSubmitted = true; waitingForPassword = false
                    closeDialog()
                    doRestoreCryptWithPassword(uri, password, format)
                }
            }
        )
        pwDialog.setOnDismissListener {
            if (!passwordSubmitted) {
                waitingForPassword = false
                if (activePasswordDialog === pwDialog) activePasswordDialog = null
                if (canOperate()) discardActiveBackupDocument()
            }
        }
        activePasswordDialog = pwDialog
        pwDialog.show()
    }

    private fun doRestoreCryptWithPassword(uri: Uri?, password: String, format: String? = null) {
        if (!canOperate()) return
        // ACTION_OPEN_DOCUMENT returns a SAF content URI. It remains usable for cloud and work
        // profile providers even when legacy shared external storage is not mounted.
        val task = EncryptedRestoreTask(this, uri, password, format)
        startBackgroundTask(task, BackupTaskResult.ResultType.RESTORE)
    }

    private fun doBackupCrypt(uri: Uri?) {
        if (!canOperate()) return
        // The shared flow reserves preparation before the password form exists, so a re-entrant
        // submission cannot start a second export onto the document this one already created.
        val flow = EncryptedBackupExportFlow(VaultSession.generation())
        if (!flow.begin(encryptedExportAuthority)) {
            discardActiveBackupDocument()
            return
        }
        encryptedExport?.close()
        encryptedExport = flow
        // Manual full-file copies and independently password-encrypted exports are distinct actions.
        run {
            waitingForPassword = true
            activePasswordDialog?.dismiss()
            var passwordSubmitted = false
            var pwDialog: EncryptedExportComposeView? = null
            val closeDialog = {
                val h = pwDialog
                if (activePasswordDialog === h) activePasswordDialog = null
                h?.dismiss()
                Unit
            }
            pwDialog = EncryptedExportComposeView(
                activity = this,
                authorized = { activePasswordDialog === pwDialog && canOperate() },
                strings = AndroidBackupDialogStrings.of(this),
                words = AndroidBackupDialogStrings.exportWords(this),
                onConfirm = { newPassword ->
                    if (flow.prepared(encryptedExportAuthority)) {
                        passwordSubmitted = true
                        waitingForPassword = false
                        closeDialog()
                        doBackupCryptWithPassword(uri, newPassword)
                    } else {
                        closeDialog()
                        abandonEncryptedExport(flow)
                    }
                    null
                },
                onDismiss = closeDialog,
                onSnapshot = {
                    if (activePasswordDialog === pwDialog && canOperate() &&
                        flow.prepared(encryptedExportAuthority)) {
                        passwordSubmitted = true; waitingForPassword = false
                        closeDialog()
                        startBackgroundTask(com.fairuniversal.offlineotp.Tasks.VaultSnapshotBackupTask(this, uri), BackupTaskResult.ResultType.BACKUP)
                    }
                },
                onMigrateAndSnapshot = { currentPassword ->
                    if (activePasswordDialog === pwDialog && canOperate() &&
                        flow.prepared(encryptedExportAuthority)) {
                        passwordSubmitted = true; waitingForPassword = false
                        closeDialog()
                        startBackgroundTask(com.fairuniversal.offlineotp.Tasks.VaultSnapshotBackupTask(this, uri, currentPassword), BackupTaskResult.ResultType.BACKUP)
                    }
                }
            )
            pwDialog.setOnDismissListener {
                if (!passwordSubmitted) {
                    if (activePasswordDialog === pwDialog) activePasswordDialog = null
                    abandonEncryptedExport(flow)
                }
            }
            activePasswordDialog = pwDialog
            pwDialog.show()
        }
    }

    /**
     * Gives up on one encrypted export.
     *
     * The flow decides whether the request still owned the document. One that reached WRITING owns
     * it: a write cannot be cancelled mid-flight without risking a truncated export, so the document
     * stays and the terminal outcome clears the action — the desktop's session documents the same
     * rule. One that is still preparing leaves a file it just created, and that file is removed.
     */
    private fun abandonEncryptedExport(flow: EncryptedBackupExportFlow) {
        waitingForPassword = false
        if (encryptedExport === flow) encryptedExport = null
        val writing = flow.phase == EncryptedBackupExportPhase.WRITING
        flow.close()
        if (!writing && canOperate()) discardActiveBackupDocument()
    }

    private fun doBackupCryptWithPassword(uri: Uri?, password: String) {
        if (!canOperate()) return
        try {
            val entries = readOwnedEntries()
            try {
                startBackgroundTask(EncryptedBackupTask(this, entries, password, uri), BackupTaskResult.ResultType.BACKUP)
            } finally {
                for (entry in entries) entry.destroy()
            }
        } catch (error: RuntimeException) {
            discardActiveBackupDocument()
            showBackupFeedback(R.string.backup_toast_export_failed)
        }
    }

    override fun shouldDestroyOnScreenOff(): Boolean {
        return BackupScreenOffPolicy.shouldFinish(
            allowExit = allowExit,
            pickerPending = pendingPickerRequestCode != null,
            actionPending = activeActionRequestCode != null ||
                waitingForPassword,
            resumePending = pendingResumeRequestCode != null
        )
    }

    companion object {
        private const val STATE_PENDING_PICKER_REQUEST = "pending_picker_request"
        private const val STATE_LOCKED_WHILE_PICKER = "locked_while_picker"
        private const val STATE_PENDING_RESUME_REQUEST = "pending_resume_request"
        private const val STATE_PENDING_RESUME_URI = "pending_resume_uri"
        private const val STATE_PENDING_RESUME_REPLACE = "pending_resume_replace"
        private const val STATE_ACTIVE_ACTION = "active_action"
        private const val STATE_ACTIVE_URI = "active_uri"
        private const val STATE_ACTIVE_REPLACE = "active_replace"
        private const val STATE_WAITING_FOR_PASSWORD = "waiting_for_password"
        private const val STATE_RELOAD = "reload"
        private const val STATE_REPLACE_MODE = "replaceExisting"
        private const val STATE_CURRENT_TASK = "current_task"
        private const val INVALID_REQUEST_CODE = -1

        /**
         * The result that asks the vault screen to run one of those rows. The key travels with the
         * session generation the page was drawn for, so the vault screen can refuse a result that
         * outlived its session instead of running it against a different vault.
         */
        fun backupPageToolHandOff(key: String, reload: Boolean): Intent = Intent()
            .putExtra("reload", reload)
            .putExtra(Constants.EXTRA_BACKUP_PAGE_TOOL, key)
            .putExtra(Constants.EXTRA_VAULT_TOOL_GENERATION, VaultSession.generation().toString())

        /**
         * The page's rows whose flow is the vault screen's: the same entries its tools bar offers,
         * minus the two the page runs itself. The page finishes with the row's key instead of
         * growing a second copy of the picker, dialog or preference behind it.
         */
        private val HANDED_OFF_TOOLS = setOf(
            VaultTool.AUTOMATIC_BACKUP.name,
            VaultTool.EXPORT_ARCHIVES.name, VaultTool.EXPORT_PASSWORDS.name,
            VaultTool.EXPORT_EMAIL.name, VaultTool.EXPORT_THUNDERBIRD.name,
            VaultTool.EXPORT_SSHBOSS.name, VaultTool.BACKUP_TIMESTAMP.name,
            VaultTool.IMPORT_URI.name, VaultTool.IMPORT_PASSWORDS.name,
            VaultTool.IMPORT_EMAIL.name, VaultTool.IMPORT_THUNDERBIRD.name,
            VaultTool.IMPORT_SSHBOSS.name
        )
    }
}
