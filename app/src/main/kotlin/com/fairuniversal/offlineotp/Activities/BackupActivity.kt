package com.fairuniversal.offlineotp.Activities

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewStub
import android.view.ViewGroup
import android.widget.Toast

import androidx.appcompat.widget.Toolbar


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
import com.fairuniversal.offlineotp.Utilities.StorageAccessHelper
import com.fairuniversal.offlineotp.Utilities.VaultReadResult
import com.fairuniversal.offlineotp.Utilities.VaultRestoreOperation
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.ui.host.BiometricEnableComposeView
import com.fairuniversal.offlineotp.ui.host.BackupOverviewComposeView
import com.fairuniversal.offlineotp.ui.AndroidSharedNavigationStrings
import com.fairuniversal.offlineotp.ui.portable.PortableToolGroup
import com.fairuniversal.offlineotp.ui.portable.PortableToolItem
import com.fairuniversal.offlineotp.ui.portable.SurfaceHost
import com.fairuniversal.offlineotp.ui.portable.SurfacePage
import com.fairuniversal.offlineotp.ui.portable.VaultSurfaceCatalogue
import com.fairuniversal.offlineotp.ui.AndroidBackupDialogStrings
import com.fairuniversal.offlineotp.ui.host.ComposeDialogHost
import com.fairuniversal.offlineotp.ui.host.CheckboxConfirmationComposeView
import com.fairuniversal.offlineotp.domain.RestoreWorkflow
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


    private var backupOverview: BackupOverviewComposeView? = null
    private var backupEnabled = false
    private var restoreEnabled = false
    private var backupDescription = ""
    private var backupWarning: String? = null
    private var replaceExisting = false
    private var activePasswordDialog: ComposeDialogHost? = null
    private var pendingRestoreDocument: String? = null
    private var pendingRestoreWorkflow: RestoreWorkflow? = null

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
        setContentView(R.layout.activity_container)

        val toolbar = requireNotNull(findViewById<Toolbar>(R.id.container_toolbar))
        setSupportActionBar(toolbar)
        toolbar.visibility = View.GONE // Shared Compose owns title/navigation.

        val stub = requireNotNull(findViewById<ViewStub>(R.id.container_stub))
        stub.setLayoutResource(R.layout.content_backup)
        val v = stub.inflate()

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
        val overview = BackupOverviewComposeView(this, navigation = AndroidSharedNavigationStrings.of(this)) { key ->
            if (VaultSession.isCurrent(overviewGeneration)) dispatchBackupOverviewAction(key)
        }
        overview.onBack = { onSupportNavigateUp() }
        backupOverview = overview
        (v as ViewGroup).addView(overview, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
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

    /** Non-secret projection of the existing engine/provider state into the shared page. */
    private fun publishBackupOverview() {
        val view = backupOverview ?: return
        val ready = canOperate() && allowExit && pendingPickerRequestCode == null
        val formatNames = resources.getStringArray(R.array.backup_list_type_names)
        val formats = listOf(Constants.BackupType.ENCRYPTED).map { type ->
            val label = formatNames.getOrNull(type.ordinal) ?: type.name
            PortableToolItem(key = "format:" + type.name, label = label,
                value = if (type == backupType) "Selected" else "", enabled = ready)
        }
        val actions = mapOf(
            "backup" to PortableToolItem(key = "backup", label = getString(R.string.backup_button_backup),
                enabled = ready && backupEnabled),
            "restore" to PortableToolItem(key = "restore", label = getString(R.string.backup_button_restore),
                enabled = ready && restoreEnabled)
        )
        // The inventory fixes the order of the actions; this page only supplies the words and state.
        val ordered = VaultSurfaceCatalogue.rows(SurfacePage.BACKUPS, SurfaceHost.ANDROID)
            .filter { it.section == VaultSurfaceCatalogue.BACKUP }
            .mapNotNull { actions[it.key] }
        view.render(
            title = getString(R.string.backup_activity_title),
            description = backupDescription,
            groups = listOf(
                PortableToolGroup(getString(R.string.backup_label_type), formats),
                PortableToolGroup("", ordered)
            ),
            warning = backupWarning.orEmpty(),
            busy = !allowExit
        )
    }

    /** Revalidate current session/availability rather than trusting a previously displayed frame. */
    private fun dispatchBackupOverviewAction(key: String) {
        if (!canOperate() || !allowExit || pendingPickerRequestCode != null) return
        when (key) {
            "format:ENCRYPTED" -> {
                setupBackupType(Constants.BackupType.ENCRYPTED)
            }
            "backup" -> if (backupEnabled) when (backupType) {
                Constants.BackupType.ENCRYPTED -> showSaveFileSelector(Constants.BACKUP_MIMETYPE_CRYPT,
                    Constants.BackupType.ENCRYPTED, Constants.INTENT_BACKUP_SAVE_DOCUMENT_CRYPT)
                Constants.BackupType.UNAVAILABLE -> Unit
            }
            "restore" -> if (restoreEnabled) when (backupType) {
                Constants.BackupType.ENCRYPTED -> chooseRestoreSource(Constants.INTENT_BACKUP_OPEN_DOCUMENT_CRYPT)
                Constants.BackupType.UNAVAILABLE -> Unit
            }
        }
        publishBackupOverview()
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
        backupDescription = getString(R.string.backup_label_crypt)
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
        pendingRestoreDocument = null
        pendingRestoreWorkflow?.cancel(); pendingRestoreWorkflow = null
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
        if (allowExit) {
            discardActiveBackupDocument()
            finishWithResult()
            super.onBackPressed()
        }
    }

    public override fun onDestroy() {
        pendingRestoreDocument = null
        pendingRestoreWorkflow?.cancel(); pendingRestoreWorkflow = null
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
        pendingRestoreWorkflow?.cancel(); pendingRestoreWorkflow = null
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

    private val feedbackHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var feedbackExpiry: Runnable? = null

    private fun clearBackupFeedback() {
        feedbackExpiry?.let { feedbackHandler.removeCallbacks(it) }
        feedbackExpiry = null
    }

    private fun showBackupFeedback(message: Int) = showBackupFeedback(getString(message))

    private fun showBackupFeedback(message: String) {
        if (!canOperate()) return
        val page = backupOverview ?: return
        clearBackupFeedback()
        val revision = page.showNotice(message)
        val expiry = Runnable { page.dismissNotice(revision) }
        feedbackExpiry = expiry
        feedbackHandler.postDelayed(expiry, 5000L)
    }

    override fun onTaskFailure(error: TaskFailure) {
        val isBackup = activeActionRequestCode?.let(::isSaveDocumentRequest) == true ||
            currentTask == BackupTaskResult.ResultType.BACKUP
        discardActiveBackupDocument()
        showBackupFeedback(if (isBackup) R.string.backup_toast_export_failed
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
        if (result.resultType == BackupTaskResult.ResultType.BACKUP)
            handleBackupTaskResult(result)
        else if (result.resultType == BackupTaskResult.ResultType.RESTORE)
            handleRestoreTaskResult(result)
    }

    private fun handleBackupTaskResult(result: BackupTaskResult) {
        if (result.success) {
            // Do not forward arbitrary task payloads (or provider text) through Activity results.
            completedBackupNotice = "export_success"
            finishWithResult()
        } else {
            discardActiveBackupDocument()
            val failureMessage = result.messageId.takeIf { it != 0 } ?: R.string.backup_toast_export_failed
            showBackupFeedback(failureMessage)
        }
    }

    private fun handleRestoreTaskResult(result: BackupTaskResult) {
        if (result.success) {
            previewRestore(result.payload!!, true)
        } else {
            clearActiveAction()
            if (result.messageId != 0)
                showBackupFeedback(result.messageId)
            else
                showBackupFeedback(R.string.backup_toast_import_failed)
        }
    }

    override fun setupUiForTaskState(running: Boolean) {
        if (currentTask == BackupTaskResult.ResultType.BACKUP)
            showBackupProgress(running)
        else if (currentTask == BackupTaskResult.ResultType.RESTORE)
            showRestoreProgress(running)
    }

    /** Starts a task and remembers which progress indicator belongs to it. */
    protected fun startBackgroundTask(task: UiBasedBackgroundTask<BackupTaskResult>, type: BackupTaskResult.ResultType) {
        currentTask = type
        startBackgroundTask(task)
    }

    private fun toggleInProgressMode(running: Boolean) {
        try {
            allowExit = !running

            backupEnabled = !running
            restoreEnabled = !running
        } finally { publishBackupOverview() }
    }

    private fun showBackupProgress(running: Boolean) {
        try {
            toggleInProgressMode(running)
        } finally { publishBackupOverview() }
    }

    private fun showRestoreProgress(running: Boolean) {
        try {
            toggleInProgressMode(running)
        } finally { publishBackupOverview() }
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
            } catch (e: ActivityNotFoundException) {
                Log.d(TAG, "Failed to use ACTION_OPEN_DOCUMENT, no matching activity found!")
            } catch (e: SecurityException) {
                Log.d(TAG, "ACTION_OPEN_DOCUMENT is not available in this profile")
            }

            val getContent = Intent(Intent.ACTION_GET_CONTENT)
            getContent.addCategory(Intent.CATEGORY_OPENABLE)
            getContent.setType("*/*")
            getContent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            try {
                startActivityForResult(getContent, intentId)
            } catch (e: ActivityNotFoundException) {
                pendingPickerRequestCode = null
                Log.d(TAG, "Failed to use ACTION_GET_CONTENT, no matching activity found!")
                showBackupFeedback(R.string.backup_toast_file_selection_failed)
            } catch (e: SecurityException) {
                pendingPickerRequestCode = null
                Log.d(TAG, "ACTION_GET_CONTENT is not available in this profile")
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
        pendingRestoreWorkflow?.cancel()
        val workflow = RestoreWorkflow()
        val generation = VaultSession.generation()
        val ticket = workflow.start(generation, false)
        val decoded = try { DatabaseHelper.stringToEntries(text) } catch (_: Exception) { null }
        val accepted = try { decoded != null && workflow.decoded(ticket, VaultSession.generation(), canOperate(),
            decoded.size, decoded.toHashSet().size == decoded.size) }
            finally { decoded?.forEach { it.destroy() }; decoded?.clear() }
        if (!accepted) { clearActiveAction(); showBackupFeedback(R.string.backup_toast_import_failed); return }
        pendingRestoreDocument = text; pendingRestoreWorkflow = workflow
        var dialog: CheckboxConfirmationComposeView? = null
        dialog = CheckboxConfirmationComposeView(this, "Restore full backup", "Backup contains ${workflow.count} entries. Nothing changes until you confirm.",
            "Replace existing entries", "Restore", "Cancel", onConfirm = { replace ->
                if (pendingRestoreWorkflow === workflow && workflow.confirm(ticket, VaultSession.generation(), canOperate(), replace)) {
                    val document = pendingRestoreDocument
                    pendingRestoreDocument = null; pendingRestoreWorkflow = null
                    dialog?.dismiss(); if (activePasswordDialog === dialog) activePasswordDialog = null
                    replaceExisting = workflow.replace
                    if (document != null && workflow.beginInstall(ticket, VaultSession.generation(), canOperate(), workflow.count) && restoreEntries(document, finish)) workflow.installed(ticket, true)
                    else { workflow.cancel(); clearActiveAction() }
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
            val message = when (outcome) {
                is TaskOutcome.Failure -> R.string.backup_toast_export_failed
                is TaskOutcome.Value -> if (outcome.value.success) 0 else
                    outcome.value.messageId.takeIf { it != 0 } ?: R.string.backup_toast_export_failed
                is TaskOutcome.Cancelled -> 0
            }
            if (message != 0) Toast.makeText(app, message, Toast.LENGTH_LONG).show()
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
            onDecodeSelected = { password, format, variant ->
                if (activePasswordDialog === pwDialog && canOperate()) {
                    passwordSubmitted = true; waitingForPassword = false
                    closeDialog()
                    doRestoreCryptWithPassword(uri, password, format, variant)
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

    private fun doRestoreCryptWithPassword(uri: Uri?, password: String, format: String? = null, variant: String = "encrypted") {
        if (!canOperate()) return
        // ACTION_OPEN_DOCUMENT returns a SAF content URI. It remains usable for cloud and work
        // profile providers even when legacy shared external storage is not mounted.
        val task = EncryptedRestoreTask(this, uri, password, format, variant)
        startBackgroundTask(task, BackupTaskResult.ResultType.RESTORE)
    }

    private fun doBackupCrypt(uri: Uri?) {
        if (!canOperate()) return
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
                minPasswordLength = Constants.AUTH_MIN_PASSWORD_LENGTH,
                strings = AndroidBackupDialogStrings.of(this),
                tooShortMessage = getString(
                    R.string.settings_label_short_password,
                    Constants.AUTH_MIN_PASSWORD_LENGTH
                ),
                onConfirm = { newPassword ->
                    passwordSubmitted = true
                    waitingForPassword = false
                    closeDialog()
                    doBackupCryptWithPassword(uri, newPassword)
                    null
                },
                onDismiss = closeDialog,
                onSnapshot = {
                    if (activePasswordDialog === pwDialog && canOperate()) {
                        passwordSubmitted = true; waitingForPassword = false
                        closeDialog()
                        startBackgroundTask(com.fairuniversal.offlineotp.Tasks.VaultSnapshotBackupTask(this, uri), BackupTaskResult.ResultType.BACKUP)
                    }
                },
                onMigrateAndSnapshot = { currentPassword ->
                    if (activePasswordDialog === pwDialog && canOperate()) {
                        passwordSubmitted = true; waitingForPassword = false
                        closeDialog()
                        startBackgroundTask(com.fairuniversal.offlineotp.Tasks.VaultSnapshotBackupTask(this, uri, currentPassword), BackupTaskResult.ResultType.BACKUP)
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
        private val TAG: String = BackupActivity::class.java.simpleName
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
    }
}
