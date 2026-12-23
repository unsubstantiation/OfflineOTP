package com.fairuniversal.offlineotp.Activities

import com.fairuniversal.offlineotp.ui.host.SingleChoiceSelectionComposeView
import com.fairuniversal.offlineotp.ui.AndroidSharedProgressStrings

import android.widget.FrameLayout
import android.view.ViewGroup
import com.fairuniversal.offlineotp.View.AndroidIssuerArtwork
import com.fairuniversal.offlineotp.View.AndroidCardCommand
import com.fairuniversal.offlineotp.ui.vault.VaultViewHost
import com.fairuniversal.offlineotp.ui.vault.VaultActions
import com.fairuniversal.offlineotp.ui.vault.VaultTool
import com.fairuniversal.offlineotp.ui.vault.HardwarePageAction
import com.fairuniversal.offlineotp.ui.host.TimedNotice
import com.fairuniversal.offlineotp.ui.vault.VaultAppearance
import com.fairuniversal.offlineotp.ui.vault.VaultEntryKind
import com.fairuniversal.offlineotp.ui.AndroidEmailDialogStrings
import com.fairuniversal.offlineotp.ui.AndroidEmailImportStrings
import com.fairuniversal.offlineotp.ui.AndroidUriImportStrings
import com.fairuniversal.offlineotp.ui.AndroidArchiveExportStrings
import com.fairuniversal.offlineotp.ui.AndroidPasswordExportStrings
import com.fairuniversal.offlineotp.ui.AndroidAutoLockStrings
import com.fairuniversal.offlineotp.ui.AndroidSharedCardLayoutStrings
import com.fairuniversal.offlineotp.ui.AndroidStorageLocationStrings
import com.fairuniversal.offlineotp.ui.AndroidPasswordChangeStrings
import com.fairuniversal.offlineotp.ui.AndroidSharedThumbnailPickerStrings
import com.fairuniversal.offlineotp.ui.AndroidSharedEmailAccountStrings
import com.fairuniversal.offlineotp.ui.AndroidSharedPasswordImportStrings
import com.fairuniversal.offlineotp.ui.AndroidSshBossExportStrings
import com.fairuniversal.offlineotp.ui.AndroidSshBossImportStrings
import com.fairuniversal.offlineotp.ui.AndroidVaultStrings
import com.fairuniversal.offlineotp.ui.host.StorageLocationComposeView
import com.fairuniversal.offlineotp.ui.host.ArchiveExportComposeView
import com.fairuniversal.offlineotp.ui.host.AutoLockComposeView
import com.fairuniversal.offlineotp.ui.host.CardDisplayComposeView
import com.fairuniversal.offlineotp.ui.host.ComposeDialogHost
import com.fairuniversal.offlineotp.ui.host.DeleteConfirmationComposeView
import com.fairuniversal.offlineotp.ui.host.EmailImportPasswordComposeView
import com.fairuniversal.offlineotp.ui.host.EntryDetailsComposeView
import com.fairuniversal.offlineotp.ui.host.HideableNoticeComposeView
import com.fairuniversal.offlineotp.ui.host.MultiChoiceSelectionComposeView
import com.fairuniversal.offlineotp.ui.host.PasswordChangeComposeView
import com.fairuniversal.offlineotp.ui.host.PasswordExportComposeView
import com.fairuniversal.offlineotp.ui.host.PasswordImportComposeView
import com.fairuniversal.offlineotp.ui.host.UriImportComposeView
import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import com.fairuniversal.offlineotp.Utilities.AppPreferences
import android.provider.Settings as AndroidSettings
import android.text.TextUtils
import android.view.View

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner

import com.google.zxing.integration.android.IntentIntegrator

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Tasks.AuthenticationOutcome
import com.fairuniversal.offlineotp.Tasks.AuthenticationTask
import com.fairuniversal.offlineotp.Tasks.ChangeCredentialsTask
import com.fairuniversal.offlineotp.Tasks.TaskOutcome
import com.fairuniversal.offlineotp.Tasks.UiBasedBackgroundTask
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.InputPolicy
import com.fairuniversal.offlineotp.Utilities.EntryUsage
import com.fairuniversal.offlineotp.Utilities.Constants.AuthMethod
import com.fairuniversal.offlineotp.Utilities.Constants.EncryptionType
import com.fairuniversal.offlineotp.Utilities.AuthenticationResultPolicy
import com.fairuniversal.offlineotp.Utilities.BrowserPasswordCsv
import com.fairuniversal.offlineotp.Utilities.EmailMaterial
import com.fairuniversal.offlineotp.Utilities.SshBossCredentials
import com.fairuniversal.offlineotp.Utilities.PasswordCsvExport
import com.fairuniversal.offlineotp.Utilities.PasswordImport
import com.fairuniversal.offlineotp.Utilities.ThunderbirdCsv
import com.fairuniversal.offlineotp.Utilities.ThunderbirdImport
import com.fairuniversal.offlineotp.Utilities.BoundedInputReader
import com.fairuniversal.offlineotp.View.EntryListPresentation
import com.fairuniversal.offlineotp.Utilities.DatabaseHelper
import com.fairuniversal.offlineotp.Utilities.EncryptionHelper
import com.fairuniversal.offlineotp.Utilities.HandlerTimerScheduler
import com.fairuniversal.offlineotp.Utilities.GoogleAuthenticatorMigration
import com.fairuniversal.offlineotp.Utilities.MigrationBatchCollector
import com.fairuniversal.offlineotp.Utilities.MigrationBatchStatus
import com.fairuniversal.offlineotp.Utilities.MigrationError
import com.fairuniversal.offlineotp.Utilities.MigrationParseResult
import com.fairuniversal.offlineotp.Utilities.PendingMigrationImport
import com.fairuniversal.offlineotp.Utilities.KeyStoreHelper
import com.fairuniversal.offlineotp.Utilities.NotificationHelper
import com.fairuniversal.offlineotp.Utilities.PendingEntryImport
import com.fairuniversal.offlineotp.Utilities.ScanQRCodeFromFile
import com.fairuniversal.offlineotp.Utilities.ScreenTimerController
import com.fairuniversal.offlineotp.Utilities.SessionCommandResult
import com.fairuniversal.offlineotp.Utilities.StorageAccessHelper
import com.fairuniversal.offlineotp.domain.SessionLockReason
import com.fairuniversal.offlineotp.Utilities.TokenCalculator
import com.fairuniversal.offlineotp.Utilities.VaultReadResult
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.Utilities.applyAutoLockSettings
import com.fairuniversal.offlineotp.Utilities.applyCardDisplaySelection
import com.fairuniversal.offlineotp.Utilities.currentAutoLockSeconds
import com.fairuniversal.offlineotp.Utilities.currentCardDisplaySelection
import com.fairuniversal.offlineotp.Utilities.setSearchValues
import com.fairuniversal.offlineotp.View.AndroidVaultController
import com.fairuniversal.offlineotp.ui.portable.PendingPlaintextExport
import com.fairuniversal.offlineotp.ui.portable.VaultModalKind
import com.fairuniversal.offlineotp.ui.portable.VaultModalNavigation
import com.fairuniversal.offlineotp.ui.portable.VaultModalPort

import java.util.Arrays
import java.util.HashMap
import java.util.Locale

import javax.crypto.SecretKey
import com.fairuniversal.offlineotp.domain.AccountName
import com.fairuniversal.offlineotp.domain.ExportFileNames

/** Main screen hosting the shared vault Compose screen and the authentication flow. */
open class MainActivity : BaseActivity(), SharedPreferences.OnSharedPreferenceChangeListener {

    internal var adapter: AndroidVaultController? = null
    internal var passwordImportPending = false
    internal var passwordImportBytes: ByteArray? = null
    internal var passwordImportPreview: List<Entry>? = null
    internal var passwordExportName: String? = null
    internal var passwordExportDigest: String? = null
    internal var passwordPendingUri: Uri? = null
    /**
     * A browser-CSV export waiting for the user to pick a document. Unlike the archive export,
     * which re-reads and re-digests the entry when the picker returns, this holds the already
     * serialised bytes: several entries are exported together, so there is no single entry to
     * re-authorise against, and re-serialising would read every secret a second time.
     */
    internal val passwordCsvExport = PendingPlaintextExport()
    internal var thunderbirdPendingUri: Uri? = null
    internal var thunderbirdImportPrompt: ComposeDialogHost? = null
    internal var thunderbirdImportPreview: List<Entry>? = null
    internal val thunderbirdExport = PendingPlaintextExport()
    internal var thunderbirdExportSelectionDialog: ComposeDialogHost? = null
    internal var passwordExportPrompt: ComposeDialogHost? = null
    internal var storagePrompt: ComposeDialogHost? = null
    internal var uriImportPrompt: ComposeDialogHost? = null
    private var vaultUnavailablePrompt: ComposeDialogHost? = null
    internal var cardDisplayPrompt: ComposeDialogHost? = null
    internal var searchFieldsPrompt: ComposeDialogHost? = null
    internal var autoLockPrompt: ComposeDialogHost? = null
    internal var passwordChangePrompt: ComposeDialogHost? = null
    internal var appearancePrompt: ComposeDialogHost? = null
    internal var languagePrompt: ComposeDialogHost? = null
    internal var automaticBackupPrompt: ComposeDialogHost? = null
    internal var activePasswordChangeTask: UiBasedBackgroundTask<*>? = null
    internal var sshBossPendingUri: Uri? = null
    internal val sshBossExport = PendingPlaintextExport()
    internal var composeVaultView: VaultViewHost? = null
    /** One navigation state machine for the vault and its pages, shared with the desktop host. */
    internal val vaultPageNavigation = com.fairuniversal.offlineotp.ui.vault.VaultPageNavigation()
    /**
     * One replacement rule for the Activity's prompts, on the same shared state machine the desktop
     * applies to every form. Before this, each prompt owned a slot of its own and nothing retired a
     * sibling, so the phone could stack a card-display dialog on an auto-lock one where the desktop
     * replaced it. Kinds the vault controller owns are retired through its own [dismissModal].
     */
    internal val vaultModalNavigation = VaultModalNavigation(
        object : VaultModalPort {
            override fun generation() = VaultSession.generation()
            override fun authorized() = !isFinishing() && VaultSession.getKey() != null
            override fun dismiss(kind: VaultModalKind) = dismissModal(kind)
            override fun clearFeedback() = Unit
        }
    )
    /** The hardware page, drawn over this frame instead of in a window of its own. */
    private var hardwarePageHost: HardwarePageHost? = null
    /** The About page, drawn over this frame instead of in a window of its own. */
    private var aboutPageHost: AboutPageHost? = null
    internal var composeVaultGeneration: Long = -1L
    internal var composeVaultAppearance: VaultAppearance? = null

    private var encryptionType: EncryptionType = EncryptionType.KEYSTORE
    private var requireAuthentication = false
    private var authenticationPending = false
    private var authenticationGeneration: Long = 0
    private var pendingBackupActionCode: Int? = null
    private var pendingBackupUri: Uri? = null
    private var pendingBackupReplace = false
    internal var pendingImport: PendingEntryImport? = null
    internal var activeImportDialog: ComposeDialogHost? = null
    internal var migrationCollector: MigrationBatchCollector? = null
    /** Choice retained while a first QR is being read by the native scanner/picker. */
    internal var migrationScanAllowAdditional: Boolean? = null
    internal var pendingMigrationImport: PendingMigrationImport? = null
    internal var activeMigrationDialog: ComposeDialogHost? = null
    internal var awaitingMigrationQr = false
    private val processObserver = ProcessLifecycleObserver()

    internal var recreateActivity = false

    private var screenTimers: ScreenTimerController? = null

    private var filterString: String? = null


    internal fun scanQRCode() {
        IntentIntegrator(this)
            // Restrict the decoder to the provisioning format we actually import. The embedded
            // scanner otherwise tries every barcode family, which can make small QR codes on
            // another phone's display take many frames (or never reach a useful decode).
            .setDesiredBarcodeFormats(IntentIntegrator.QR_CODE)
            .setPrompt(getString(R.string.button_scan_qr))
            .setOrientationLocked(false)
            .setBeepEnabled(false)
            .setCaptureActivity(SecureCaptureActivity::class.java)
            .initiateScan()
    }

    private var introPending = false
    private var introGeneration: Long = 0

    private fun showFirstTimeWarning() {
        if (introPending) return
        introPending = true
        introGeneration = VaultSession.generation()
        val introIntent = Intent(this, IntroScreenActivity::class.java)
        startActivityForResult(introIntent, Constants.INTENT_MAIN_INTRO)
    }

    /** Starts the configured authentication flow, showing [messageId] as prompt. */
    fun authenticate(messageId: Int) {
        if (terminalAuthenticationFailure || authenticationPending) return
        val attempt = VaultSession.beginUnlock().generation
        requireAuthentication = false
        authenticationPending = true
        authenticationGeneration = attempt
        val authMethod = settings!!.getAuthMethod()
        if (authMethod == AuthMethod.DEVICE) {
            val manager = getSystemService(KEYGUARD_SERVICE) as KeyguardManager?
            if (manager == null || !manager.isKeyguardSecure()) {
                vaultUnavailable()
                return
            }
            val challenge = manager.createConfirmDeviceCredentialIntent(
                getString(R.string.dialog_title_auth), getString(R.string.dialog_msg_auth))
            if (challenge == null) {
                vaultUnavailable()
                return
            }
            startActivityForResult(challenge, Constants.INTENT_MAIN_AUTHENTICATE)
        } else if (authMethod == AuthMethod.PASSWORD) {
            val challenge = Intent(this, AuthenticateActivity::class.java)
            challenge.putExtra(Constants.EXTRA_AUTH_MESSAGE, messageId)
            challenge.putExtra(Constants.EXTRA_AUTH_ALLOW_HARDWARE, true)
            startActivityForResult(challenge, Constants.INTENT_MAIN_AUTHENTICATE)
        } else {
            vaultUnavailable()
        }
    }

    private fun vaultUnavailable() {
        authenticationPending = false
        VaultSession.fail(com.fairuniversal.offlineotp.domain.SessionFailure.VAULT_UNAVAILABLE)
        vaultUnavailablePrompt?.dismiss()
        var host: EntryDetailsComposeView? = null
        val closeAndFinish = {
            val h = host
            if (vaultUnavailablePrompt === h) vaultUnavailablePrompt = null
            h?.dismiss()
            finishAndRemoveTask()
        }
        host = EntryDetailsComposeView(
            activity = this,
            title = getString(R.string.security_vault_error_title),
            body = getString(R.string.security_vault_error),
            confirmLabel = getString(R.string.button_ok),
            onDismiss = closeAndFinish
        )
        vaultUnavailablePrompt = host
        host.show()
    }

    private var pendingBackupNotice: Pair<Long, Int>? = null

    private fun acceptBackupFeedback(result: Intent) {
        val generation = result.getStringExtra("backup_feedback_generation")?.toLongOrNull() ?: return
        if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) return
        val message = when (result.getStringExtra("backup_feedback_kind")) {
            "export_success" -> R.string.backup_toast_export_success
            "import_success" -> R.string.backup_toast_import_success
            "export_failed" -> R.string.backup_toast_file_creation_failed
            "import_failed" -> R.string.backup_toast_import_failed
            else -> return
        }
        pendingBackupNotice = generation to message
        deliverBackupFeedback()
    }

    private var pendingBiometricNotice: Pair<Long, Int>? = null

    private fun acceptBiometricFeedback(result: Intent?, generation: Long) {
        if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) return
        val message = com.fairuniversal.offlineotp.Utilities.PasswordBiometricEnrollment.readNotice(result) ?: return
        pendingBiometricNotice = generation to message
        deliverBiometricFeedback()
    }

    private fun deliverBiometricFeedback() {
        val pending = pendingBiometricNotice ?: return
        if (!VaultSession.isCurrent(pending.first)) { pendingBiometricNotice = null; return }
        if (!feedbackForeground || composeVaultView == null || composeVaultGeneration != pending.first) return
        val key = VaultSession.getKey() ?: return
        if (adapter?.encryptionKey !== key) return
        pendingBiometricNotice = null
        if (!showVaultFeedback(pending.second, pending.first) && pendingBiometricNotice == null &&
            VaultSession.isCurrent(pending.first)) pendingBiometricNotice = pending
    }

    internal fun deliverBackupFeedback() {
        deliverBiometricFeedback()
        val pending = pendingBackupNotice ?: return
        if (!VaultSession.isCurrent(pending.first)) { pendingBackupNotice = null; return }
        val key = VaultSession.getKey() ?: return
        if (composeVaultView == null || composeVaultGeneration != pending.first || adapter?.encryptionKey !== key) return
        if (!feedbackForeground) return
        pendingBackupNotice = null // Consume before publishing; reentrant deliveries cannot replay it.
        if (!showVaultFeedback(pending.second, pending.first) && pendingBackupNotice == null &&
            VaultSession.isCurrent(pending.first)) pendingBackupNotice = pending
    }

    private var terminalAuthenticationFailure = false
    private var feedbackForeground = false
    private val feedbackTimer = TimedNotice()

    private fun clearVaultFeedbackTimer() {
        feedbackTimer.clear()
    }

    internal fun showVaultFeedback(messageId: Int, expectedGeneration: Long = composeVaultGeneration) =
        showVaultFeedback(getString(messageId), expectedGeneration)

    internal fun showVaultFeedback(message: String, expectedGeneration: Long = composeVaultGeneration): Boolean {
        if (!feedbackForeground || !VaultSession.isCurrent(expectedGeneration)) return false
        val key = VaultSession.getKey() ?: return false
        if (isFinishing() || adapter?.encryptionKey !== key ||
            !VaultSession.isCurrent(composeVaultGeneration)) return false
        val page = composeVaultView ?: return false
        feedbackTimer.show(page, message)
        return true
    }

    /**
     * Picker/dialog slots torn down when the vault locks or the activity dies. Both lifecycle paths
     * run the same list; neither may grow a second copy of it.
     */
    private fun dismissTransientPrompts() {
        dismissPromptSlots()
        // The shared modal owner is terminal once the session it governed is gone.
        vaultModalNavigation.close()
    }

    /** The Activity's prompt slots, dismissed without retiring the shared modal owner. */
    private fun dismissPromptSlots() {
        cancelActivePasswordChangeTask()
        autoTimePrompt?.dismiss()
        autoTimePrompt = null
        emailExportSelectionDialog?.dismiss()
        emailExportSelectionDialog = null
        thunderbirdExportSelectionDialog?.dismiss()
        thunderbirdExportSelectionDialog = null
        passwordExportPrompt?.dismiss()
        passwordExportPrompt = null
        storagePrompt?.dismiss()
        storagePrompt = null
        uriImportPrompt?.dismiss()
        uriImportPrompt = null
        cardDisplayPrompt?.dismiss()
        cardDisplayPrompt = null
        searchFieldsPrompt?.dismiss()
        searchFieldsPrompt = null
        autoLockPrompt?.dismiss()
        autoLockPrompt = null
        passwordChangePrompt?.dismiss()
        passwordChangePrompt = null
        appearancePrompt?.dismiss()
        appearancePrompt = null
        languagePrompt?.dismiss()
        languagePrompt = null
        automaticBackupPrompt?.dismiss()
        automaticBackupPrompt = null
    }

    override fun onVaultLocked() {
        hardwarePageHost?.locked()
        pendingBackupNotice = null
        pendingBiometricNotice = null
        clearVaultFeedbackTimer()
        thunderbirdExport.clear()
        thunderbirdPendingUri = null
        clearThunderbirdImportState()
        dismissTransientPrompts()
        passwordCsvExport.clear()
        composeVaultView?.clearSshBossImport()
        sshBossPendingUri = null
        sshBossExport.clear()
        emailExport.clear()
        clearEmailImportState()
        clearPasswordImportState()
        authenticationPending = false
        introPending = false
        requireAuthentication = true
        dismissPendingImport()
        dismissMigrationImport()
        adapter?.lockEntries()
        screenTimers?.pause()
        val cards = findViewById<View>(R.id.cardList)
        cards?.visibility = View.INVISIBLE
    }

    private fun afterAuthentication() {
        if (VaultSession.getKey() == null || isFinishing()) return
        adapter?.retryPendingAutomaticBackup()
        checkAutomaticTime()
        if (adapter != null) {
            launchPendingBackupActionIfReady()
            resumePasswordOperation()
            resumeEmailImport()
            resumeThunderbirdOperation()
            resumeSshBossOperation()
        }
    }

    /** A picker may outlive a lock/recreation. Only resume against a fresh vault unlock with the same adapter. */
    internal fun vaultResumeReady(current: AndroidVaultController?): Boolean =
        current != null && !authenticationPending && !introPending && VaultSession.getKey() != null &&
            current.encryptionKey === VaultSession.getKey() && !inactivityRelockExpired()

    /** Reopens a picker-selected operation only after MainActivity has re-established the vault. */
    private fun launchPendingBackupActionIfReady() {
        if (isFinishing() || authenticationPending || adapter == null || VaultSession.getKey() == null) return
        val actionCode = pendingBackupActionCode ?: return
        val uri = pendingBackupUri
        if (uri == null || uri.getScheme() != "content") {
            clearPendingBackupAction(discardCreatedDocument = true)
            showVaultFeedback(R.string.backup_toast_import_failed)
            return
        }
        val resume = Intent(this, BackupActivity::class.java)
            .putExtra(Constants.EXTRA_BACKUP_PENDING_ACTION, actionCode)
            .putExtra(Constants.EXTRA_BACKUP_PENDING_REPLACE, pendingBackupReplace)
        resume.data = uri
        pendingBackupActionCode = null
        pendingBackupUri = null
        pendingBackupReplace = false
        startActivityForResult(resume, Constants.INTENT_MAIN_BACKUP)
    }

    private fun clearPendingBackupAction(discardCreatedDocument: Boolean) {
        val actionCode = pendingBackupActionCode
        val uri = pendingBackupUri
        if (discardCreatedDocument && uri != null &&
            (actionCode == Constants.INTENT_BACKUP_SAVE_DOCUMENT_CRYPT)) {
            StorageAccessHelper.deleteContentFile(this, uri)
        }
        pendingBackupActionCode = null
        pendingBackupUri = null
        pendingBackupReplace = false
    }

    /** Loads the entries into the adapter and refreshes the visible projection. */
    private fun populateAdapter() {
        val currentAdapter = adapter ?: return
        if (!currentAdapter.loadEntries()) {
            vaultUnavailable()
            return
        }
        currentAdapter.refreshSearch()
    }

    private fun checkAutomaticTime() {
        val autoTime = AndroidSettings.Global.getInt(getContentResolver(), AndroidSettings.Global.AUTO_TIME, 0)

        if (autoTime == 0 && !settings!!.getBoolean(R.string.settings_key_dialog_hide_auto_time, false)) {
            autoTimePrompt?.dismiss()
            autoTimePrompt = null
            val pending = object { var host: ComposeDialogHost? = null }
            val view = HideableNoticeComposeView(
                activity = this,
                title = getString(R.string.dialog_title_auto_time),
                message = getString(R.string.dialog_msg_auto_time),
                dontShowAgainLabel = getString(R.string.dialog_hint_dont_show_again),
                confirmLabel = getString(R.string.button_ok),
                initialHidden = false,
                onHiddenChanged = { checked ->
                    settings!!.setBoolean(R.string.settings_key_dialog_hide_auto_time, checked)
                },
                onDismiss = {
                    pending.host?.dismiss()
                    if (autoTimePrompt === pending.host) autoTimePrompt = null
                }
            )
            pending.host = view
            autoTimePrompt = view
            view.show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState?.getBoolean("terminal_authentication_failure", false) == true) {
            showTerminalAuthenticationFailure()
            return
        }

        if (savedInstanceState != null) {
            passwordImportPending = savedInstanceState.getBoolean("password_import_pending", false)
            passwordExportName = savedInstanceState.getString("password_export_name")
            passwordExportDigest = savedInstanceState.getString("password_export_digest")
            passwordPendingUri = savedInstanceState.getParcelable("password_pending_uri")
            thunderbirdPendingUri = savedInstanceState.getParcelable("thunderbird_pending_uri")
            sshBossPendingUri = savedInstanceState.getParcelable("sshboss_pending_uri")
            pendingBackupActionCode = savedInstanceState.getInt(STATE_PENDING_BACKUP_ACTION, INVALID_BACKUP_ACTION)
                .takeIf { it != INVALID_BACKUP_ACTION }
            pendingBackupUri = savedInstanceState.getParcelable(STATE_PENDING_BACKUP_URI)
            pendingBackupReplace = savedInstanceState.getBoolean(STATE_PENDING_BACKUP_REPLACE, false)
            val savedAuthPending = savedInstanceState.getBoolean(STATE_AUTH_PENDING, false)
            val savedAuthGen = savedInstanceState.getLong(STATE_AUTH_GENERATION, -1L)
            if (savedAuthPending && savedAuthGen >= 0L && VaultSession.isCurrent(savedAuthGen)) {
                authenticationPending = true
                authenticationGeneration = savedAuthGen
            }
            val savedIntroPending = savedInstanceState.getBoolean(STATE_INTRO_PENDING, false)
            val savedIntroGen = savedInstanceState.getLong(STATE_INTRO_GENERATION, -1L)
            if (savedIntroPending && savedIntroGen >= 0L && VaultSession.isCurrent(savedIntroGen)) {
                introPending = true
                introGeneration = savedIntroGen
            }
        }

        setTitle(R.string.app_name)

        // The base activity already applied the policy for a visible window; re-applying here keeps
        // this screen correct if it is recreated by a preference change mid-session.
        applyScreenshotPolicyForForeground()

        // The vault is the shared Compose view; this frame only gives it an id the activity and its
        // tests can find. The layout file that held this one FrameLayout went with the other stub
        // layouts, so no activity in the app inflates a layout to hold a Compose view any more.
        val content = android.widget.FrameLayout(this)
        content.id = R.id.cardList
        setContentView(content)

        AppPreferences.setDefaultValues(this, R.xml.preferences, false)
        settings!!.registerPreferenceChangeListener(this)

        encryptionType = settings!!.getEncryption()

        // Reuse the in-process session across Activity recreation; never serialize keys in saved state.
        requireAuthentication = !authenticationPending && !introPending && VaultSession.getKey() == null &&
                (settings!!.getAuthMethod() != AuthMethod.NONE || encryptionType == EncryptionType.PASSWORD)

        setBroadcastCallback {
            if (settings!!.getRelockOnScreenOff()) onVaultLocked()
        }

        ProcessLifecycleOwner.get().lifecycle.addObserver(processObserver)

        if (!settings!!.getFirstTimeWarningShown()) {
            if (!introPending) showFirstTimeWarning()
        } else if (!requireAuthentication && !authenticationPending && !introPending) {
            afterAuthentication()
        }

        val cardAdapter = AndroidVaultController(this, object : AndroidVaultController.Changes {
            override fun changed() { publishComposeVault() }
            override fun itemChanged(position: Int) = changed()
            override fun itemMoved(from: Int, to: Int) = changed()
            override fun itemRemoved(position: Int) = changed()
        })
        adapter = cardAdapter
        // No chip selected is a real state, and the one the other clients start in: null keeps the whole
        // vault on screen. Only a remembered tab narrows it.
        val selectedCategory = savedInstanceState?.getInt(STATE_ENTRY_CATEGORY, NO_CATEGORY) ?: NO_CATEGORY
        cardAdapter.setCategory(EntryListPresentation.Category.entries.getOrNull(selectedCategory))
        NotificationHelper.initializeNotificationChannels(this)

        cardAdapter.setCallback(object : AndroidVaultController.Callback {
            override fun onMoveEventStart() {
                stopUpdater()
            }

            override fun onMoveEventStop() {
                startUpdater()
            }
        })

        screenTimers = ScreenTimerController(HandlerTimerScheduler(), Runnable { renderTokenTick() },
            Runnable { authenticate(R.string.auth_msg_authenticate) })

        if (savedInstanceState != null) {
            setFilterString(savedInstanceState.getString("filterString", ""))
        }

    }

    private fun checkIntent() {
        val callingIntent = getIntent()
        if (callingIntent != null && callingIntent.getAction() != null) {
            // Cache and reset the action to prevent the same intent from being evaluated multiple times
            val intentAction = callingIntent.getAction()
            val intentData = if (intentAction == Intent.ACTION_VIEW) callingIntent.getDataString() else null
            callingIntent.setAction(null)
            if (intentAction == Intent.ACTION_VIEW) callingIntent.data = null

            when (intentAction) {
                INTENT_SCAN_QR -> scanQRCode()
                INTENT_IMPORT_QR -> showOpenFileSelector(Constants.INTENT_MAIN_QR_OPEN_IMAGE)
                INTENT_ENTER_DETAILS -> showSharedCreation()
                Intent.ACTION_VIEW -> {
                    if (GoogleAuthenticatorMigration.isMigration(intentData)) {
                        addMigrationQRCode(intentData)
                        return
                    }
                    if (migrationCollector != null) {
                        showMigrationProgress(R.string.google_import_expected_qr)
                        return
                    }
                    var parsedEntry: Entry? = null
                    try {
                        val epoch = VaultSession.generation()
                        val entry = Entry(intentData)
                        parsedEntry = entry
                        showImportConfirmation(entry, epoch, R.string.security_import_title,
                            importPreviewText(entry), R.string.button_ok, R.string.toast_intent_creation_failed)
                        parsedEntry = null // The confirmation owns the entry until it is consumed or dismissed.
                    } catch (_: Exception) {
                        parsedEntry?.destroy()
                        showVaultFeedback(R.string.toast_intent_creation_failed)
                    }
                }
            }
        }
    }

    fun stopUpdater() {
        screenTimers?.stopTicks()
    }

    fun startUpdater() {
        screenTimers?.startTicks()
    }

    /**
     * Replaces the cached intent when a new intent arrives on an existing instance so [onResume]
     * evaluates the new action (after authentication if the vault is locked).
     */
    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent == null) return
        setIntent(intent)
        if (!isFinishing() && !authenticationPending && adapter?.encryptionKey != null)
            checkIntent()
    }

    public override fun onResume() {
        super.onResume()
        feedbackForeground = true
        hardwarePageHost?.resume()

        if (terminalAuthenticationFailure || isFinishing() || authenticationPending || introPending) return
        if (!settings!!.getFirstTimeWarningShown()) return
        if (requireAuthentication) {
            if (settings!!.getAuthMethod() != AuthMethod.NONE ||
                    settings!!.getEncryption() == EncryptionType.PASSWORD) {
                authenticate(R.string.auth_msg_authenticate)
                return
            }
            requireAuthentication = false
        }
        val currentAdapter = adapter ?: return
        if (currentAdapter.encryptionKey == null) {
            val sessionKey = VaultSession.getKey()
            if (sessionKey != null) {
                currentAdapter.encryptionKey = sessionKey
                populateAdapter()
            } else {
                updateEncryption(null)
            }
        } else {
            populateAdapter()
        }
        if (authenticationPending || currentAdapter.encryptionKey == null || isFinishing()) return
        // The inactivity deadline also covers the time spent in the background or with the
        // screen off, where the timer callback could not run. Lock before handling any intent so
        // an idle-expired session is never used. Re-arm first, so the unlock that this request
        // triggers is not immediately considered idle again.
        if (inactivityRelockExpired()) {
            restartInactivityTimer()
            authenticate(R.string.auth_msg_authenticate)
            return
        }
        currentAdapter.retryPendingAutomaticBackup()
        checkIntent()
        restartInactivityTimer()

        val current = filterString
        if (current != null) {
            // Keep the search filter applied after a resume
            setFilterString(current)
        }

        val cardList = requireNotNull(findViewById<View>(R.id.cardList))
        if (cardList.visibility == View.INVISIBLE)
            cardList.visibility = View.VISIBLE

        startUpdater()
        deliverBackupFeedback()
        launchPendingBackupActionIfReady()
        resumePasswordOperation()
    }

    public override fun onPause() {
        feedbackForeground = false
        hardwarePageHost?.pause()
        if (settings!!.getAuthMethod() == AuthMethod.DEVICE)
            runOnUiThread {
                requireNotNull(findViewById<View>(R.id.cardList)).visibility = View.INVISIBLE
            }
        super.onPause()
        stopUpdater()

        // Keep the idle deadline: time in the background must count towards the timeout.
        screenTimers?.suspendForeground()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("terminal_authentication_failure", terminalAuthenticationFailure)
        outState.putString("filterString", filterString)
        outState.putInt(STATE_ENTRY_CATEGORY,
            adapter?.currentCategory()?.ordinal ?: NO_CATEGORY)
        outState.putBoolean("password_import_pending", passwordImportPending)
        outState.putString("password_export_name", passwordExportName)
        outState.putString("password_export_digest", passwordExportDigest)
        outState.putParcelable("password_pending_uri", passwordPendingUri)
        outState.putParcelable("thunderbird_pending_uri", thunderbirdPendingUri)
        outState.putParcelable("sshboss_pending_uri", sshBossPendingUri)
        outState.putInt(STATE_PENDING_BACKUP_ACTION, pendingBackupActionCode ?: INVALID_BACKUP_ACTION)
        outState.putParcelable(STATE_PENDING_BACKUP_URI, pendingBackupUri)
        outState.putBoolean(STATE_PENDING_BACKUP_REPLACE, pendingBackupReplace)
        outState.putBoolean(STATE_AUTH_PENDING, authenticationPending)
        outState.putLong(STATE_AUTH_GENERATION, authenticationGeneration)
        outState.putBoolean(STATE_INTRO_PENDING, introPending)
        outState.putLong(STATE_INTRO_GENERATION, introGeneration)
    }

    override fun onSharedPreferenceChanged(prefs: SharedPreferences?, key: String?) {
        if (key == null) return
        if (key == getString(R.string.settings_key_label_size) ||
                key == getString(R.string.settings_key_label_display) ||
                key == getString(R.string.settings_key_split_group_size) ||
                key == getString(R.string.settings_key_thumbnail_size) ||
                key == getString(R.string.settings_key_show_individual_timeouts)) {
            adapter?.notifyDataSetChanged()
        } else if (key == getString(R.string.settings_key_search_includes)) {
            adapter?.clearFilter()
            filterString?.let { setFilterString(it) }
        } else if (key == getString(R.string.settings_key_tap_single) ||
                key == getString(R.string.settings_key_tap_double) ||
                key == getString(R.string.settings_key_theme) ||
                key == getString(R.string.settings_key_lang) ||
                key == getString(R.string.settings_key_enable_screenshot) ||
                key == getString(R.string.settings_key_hide_in_app_switcher) ||
                key == getString(R.string.settings_key_label_highlight_token) ||
                key == getString(R.string.settings_key_card_layout) ||
                key == com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_THEME ||
                key == com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_THEME_BLACK_AUTO ||
                key == getString(R.string.settings_key_hide_global_timeout) ||
                key == getString(R.string.settings_key_hide_issuer) ||
                key == getString(R.string.settings_key_show_prev_token)) {
            recreateActivity = true
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, intent: Intent?) {
        super.onActivityResult(requestCode, resultCode, intent)

        val result = IntentIntegrator.parseActivityResult(requestCode, resultCode, intent)
        if (result != null) {
            val wasAwaiting = awaitingMigrationQr
            val allowAdditional = migrationScanAllowAdditional ?: false
            migrationScanAllowAdditional = null
            awaitingMigrationQr = false
            if (result.getContents() != null) {
                addQRCode(result.getContents(), allowAdditional)
            } else if (wasAwaiting) {
                showMigrationProgress()
            }
        } else if (requestCode == Constants.INTENT_MAIN_BACKUP) {
            vaultPageNavigation.close()
            if (resultCode == RESULT_OK && intent != null) {
                if (intent.hasExtra(Constants.EXTRA_BACKUP_PENDING_ACTION)) {
                    val actionCode = intent.getIntExtra(Constants.EXTRA_BACKUP_PENDING_ACTION, INVALID_BACKUP_ACTION)
                    val actionUri = intent.data
                    if (actionCode != INVALID_BACKUP_ACTION && actionUri?.getScheme() == "content") {
                        pendingBackupActionCode = actionCode
                        pendingBackupUri = actionUri
                        pendingBackupReplace = intent.getBooleanExtra(Constants.EXTRA_BACKUP_PENDING_REPLACE, false)
                    } else if (actionUri != null &&
                        (actionCode == Constants.INTENT_BACKUP_SAVE_DOCUMENT_CRYPT)) {
                        StorageAccessHelper.deleteContentFile(this, actionUri)
                    }
                }
                if (intent.getBooleanExtra("reload", false)) {
                    adapter?.loadEntries()
                    refreshEntryProjection()
                }
                acceptBackupFeedback(intent)
                launchPendingBackupActionIfReady()
                // A row of the backups page whose flow is this screen's; the page finished rather
                // than implementing a second copy of the picker, dialog or preference behind it.
                intent.getStringExtra(Constants.EXTRA_BACKUP_PAGE_TOOL)?.let { key ->
                    runBackupsPageTool(
                        key,
                        intent.getStringExtra(Constants.EXTRA_VAULT_TOOL_GENERATION)?.toLongOrNull()
                    )
                }
            }
        } else if (requestCode == Constants.INTENT_MAIN_BACKUP_FOLDER) {
            // The automatic-backup form's destination pick: persist the grant, then re-aim the
            // open form at the chosen tree. Canceling simply keeps the previous destination.
            val pickedUri = if (resultCode == RESULT_OK) intent?.data else null
            if (pickedUri != null && pickedUri.getScheme() == "content") {
                val uri = pickedUri
                try {
                    getContentResolver().takePersistableUriPermission(uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                } catch (_: SecurityException) { }
                (automaticBackupPrompt as? com.fairuniversal.offlineotp.ui.host.AutomaticBackupComposeView)
                    ?.chooseFolderResult(uri.toString())
            }
        } else if (requestCode == Constants.INTENT_MAIN_SETTINGS && resultCode == RESULT_OK) {
            vaultPageNavigation.close()
            if (intent != null && intent.getBooleanExtra(Constants.EXTRA_SETTINGS_OPEN_ABOUT, false)) openAboutPage()
            if (intent != null && intent.getBooleanExtra(Constants.EXTRA_SETTINGS_OPEN_PASSWORD_CHANGE, false)) {
                openPasswordChangeDialog()
            }
            val encryptionChanged = intent != null &&
                    intent.getBooleanExtra(Constants.EXTRA_SETTINGS_ENCRYPTION_CHANGED, false)
            if (encryptionChanged) {
                val key = VaultSession.getKey()
                if (key != null) adapter?.encryptionKey = key
                else requireAuthentication = true
            }

            if (recreateActivity) {
                recreate()
            }
        } else if (requestCode == Constants.INTENT_MAIN_AUTHENTICATE) {
            val accepted = AuthenticationResultPolicy.accepts(
                resultOk = resultCode == RESULT_OK,
                requestPending = authenticationPending,
                sessionGenerationCurrent = VaultSession.isCurrent(authenticationGeneration)
            )
            if (!accepted) {
                // Cancellation, stale callbacks, and results without an outstanding challenge all
                // fail closed; the auth activity never receives permission to expose the vault.
                authenticationPending = false
                clearPendingBackupAction(discardCreatedDocument = true)
                VaultSession.lock(SessionLockReason.AUTHENTICATION)
                showTerminalAuthenticationFailure()
            } else {
                authenticationPending = false
                requireAuthentication = false
                val authKey = VaultSession.takeDerivedKey(authenticationGeneration)
                try {
                    updateEncryption(authKey, authenticationGeneration)
                } finally {
                    if (authKey != null) Arrays.fill(authKey, 0)
                }
                afterAuthentication()
                acceptBiometricFeedback(intent, authenticationGeneration)
            }
        } else if (requestCode == Constants.INTENT_MAIN_EMAIL_IMPORT) {
            if (resultCode == RESULT_OK && intent?.data?.getScheme() == "content") {
                emailImportPendingUri = intent.data
                resumeEmailImport()
            }
        } else if (requestCode == Constants.INTENT_MAIN_EMAIL_EXPORT) {
            if (resultCode == RESULT_OK && intent?.data?.getScheme() == "content") saveEmailExport(intent.data!!)
            else emailExport.clear()
        } else if (requestCode == Constants.INTENT_MAIN_PASSWORD_IMPORT) {
            if (resultCode == RESULT_OK && passwordImportPending && intent?.data?.getScheme() == "content") {
                passwordPendingUri = intent.data
                resumePasswordOperation()
            } else {
                passwordImportPending = false
            }
        } else if (requestCode == Constants.INTENT_MAIN_PASSWORD_EXPORT) {
            if (resultCode == RESULT_OK && intent?.data?.getScheme() == "content" &&
                passwordExportName != null && passwordExportDigest != null) {
                passwordPendingUri = intent.data
                resumePasswordOperation()
            } else {
                if (resultCode == RESULT_OK && intent?.data?.getScheme() == "content") StorageAccessHelper.deleteContentFile(this, intent.data)
                passwordExportName = null
                passwordExportDigest = null
            }
        } else if (requestCode == Constants.INTENT_MAIN_PASSWORD_CSV_EXPORT) {
            if (resultCode == RESULT_OK && intent?.data?.getScheme() == "content") savePasswordCsvExport(intent.data!!)
            else passwordCsvExport.clear()
        } else if (requestCode == Constants.INTENT_MAIN_THUNDERBIRD_IMPORT) {
            if (resultCode == RESULT_OK && intent?.data?.getScheme() == "content") {
                thunderbirdPendingUri = intent.data
                resumeThunderbirdOperation()
            }
        } else if (requestCode == Constants.INTENT_MAIN_THUNDERBIRD_EXPORT) {
            if (resultCode == RESULT_OK && intent?.data?.getScheme() == "content") saveThunderbirdExport(intent.data!!)
            else thunderbirdExport.clear()
        } else if (requestCode == Constants.INTENT_MAIN_SSHBOSS_IMPORT) {
            if (resultCode == RESULT_OK && intent?.data?.getScheme() == "content") {
                sshBossPendingUri = intent.data
                resumeSshBossOperation()
            }
        } else if (requestCode == Constants.INTENT_MAIN_SSHBOSS_EXPORT) {
            if (resultCode == RESULT_OK && intent?.data?.getScheme() == "content") saveSshBossExport(intent.data!!)
            else sshBossExport.clear()
        } else if (requestCode == Constants.INTENT_MAIN_QR_OPEN_IMAGE) {
            val wasAwaiting = awaitingMigrationQr
            val allowAdditional = migrationScanAllowAdditional ?: false
            migrationScanAllowAdditional = null
            awaitingMigrationQr = false
            val scanGeneration = VaultSession.generation()
            var scanFailure: Int? = null
            val contents = if (resultCode == RESULT_OK && intent != null)
                ScanQRCodeFromFile.scanQRImageReporting(this, intent.data) { scanFailure = it } else null
            if (contents != null) addQRCode(contents, allowAdditional)
            else if (wasAwaiting) showMigrationProgress(scanFailure)
            else scanFailure?.let { showVaultFeedback(it, scanGeneration) }
        } else if (requestCode == Constants.INTENT_MAIN_INTRO) {
            introPending = false
            var setupFinished = false

            if (resultCode == RESULT_OK && intent != null)
                setupFinished = intent.getBooleanExtra(Constants.EXTRA_INTRO_FINISHED, false)

            if (setupFinished) {
                requireAuthentication = false

                val key = VaultSession.takeDerivedKey(introGeneration)
                try {
                    updateEncryption(key, introGeneration)
                } finally {
                    if (key != null) Arrays.fill(key, 0)
                }

                afterAuthentication()
                acceptBiometricFeedback(intent, introGeneration)
            } else {
                finishAndRemoveTask()
            }
        }
    }

    /** (Re)creates the adapter's encryption key and reloads the entries. */
    private fun updateEncryption(newKey: ByteArray?) {
        updateEncryption(newKey, VaultSession.generation())
    }

    private fun updateEncryption(newKey: ByteArray?, expectedGeneration: Long) {
        synchronized(DatabaseHelper.DatabaseFileLock) {
            if (!VaultSession.isCurrent(expectedGeneration)) {
                vaultUnavailable()
                return
            }
            var encryptionKey: SecretKey? = null

            encryptionType = settings!!.getEncryption()

            if (encryptionType == EncryptionType.KEYSTORE) {
                encryptionKey = KeyStoreHelper.loadEncryptionKeyFromKeyStore(this, false)
            } else if (encryptionType == EncryptionType.PASSWORD) {
                if (newKey != null && newKey.isNotEmpty()) {
                    encryptionKey = EncryptionHelper.generateSymmetricKey(newKey)
                } else {
                    authenticate(R.string.auth_msg_confirm_encryption)
                }
            }

            if (encryptionKey == null) {
                if (!authenticationPending) vaultUnavailable()
                return
            }
            val loaded = DatabaseHelper.readVault(this, encryptionKey)
            if (loaded !is VaultReadResult.Loaded) {
                vaultUnavailable()
                return
            }
            loaded.close()
            if (VaultSession.activate(encryptionKey, expectedGeneration) !is SessionCommandResult.Applied) {
                vaultUnavailable()
                return
            }
            adapter?.encryptionKey = encryptionKey
            populateAdapter()
        }
    }

    /** Current search text for the dialog wiring; the property itself stays private. */
    internal fun currentFilterText(): String = filterString ?: ""

    /** Applies the search text, or the tag filter when the search is empty. */
    internal fun setFilterString(newText: String) {
        val currentAdapter = adapter ?: return
        currentAdapter.setSearchQuery(newText)
        filterString = newText
    }

    /**
     * Opens the hardware page over this frame on [action]; the page re-checks the session and the
     * key before it acts, which is why nothing about the hardware state is cached here.
     */
    internal fun openHardwarePage(action: String) {
        if (VaultSession.getKey() == null || isFinishing()) return
        val container = findViewById<ViewGroup>(android.R.id.content) ?: return
        val host = hardwarePageHost ?: HardwarePageHost(this, container, { settings })
            .also { hardwarePageHost = it }
        host.open(action)
    }

    /** Opens the About page over this frame; it reads this build's metadata when it opens. */
    internal fun openAboutPage() {
        if (isFinishing()) return
        val container = findViewById<ViewGroup>(android.R.id.content) ?: return
        val host = aboutPageHost ?: AboutPageHost(this, container).also { aboutPageHost = it }
        host.open()
    }

    internal fun launchBackupTool(action: Int) {
        if (VaultSession.getKey() == null || isFinishing()) return
        startActivityForResult(Intent(this, BackupActivity::class.java)
            .putExtra(Constants.EXTRA_VAULT_TOOL_ACTION, action)
            .putExtra(Constants.EXTRA_VAULT_TOOL_GENERATION, VaultSession.generation().toString()),
            Constants.INTENT_MAIN_BACKUP)
    }

    /**
     * Runs a backups-page row whose flow is this screen's, on the page's request.
     *
     * The page states the row and its words; the pickers, dialogs and preferences behind these
     * rows are the tools bar's, so the page hands the key back instead of growing a second copy.
     * The page's session generation travels with the key: a result that outlives its session is
     * dropped rather than run against whatever vault is open now.
     */
    private fun runBackupsPageTool(key: String, generation: Long?) {
        if (generation != null && !VaultSession.isCurrent(generation)) return
        if (VaultSession.getKey() == null || isFinishing()) return
        // The row arrives in the page's vocabulary; the commands it maps to are the tools bar's.
        when (key) {
            "qrCamera" -> { scanQRCode(); Unit }
            "qrImageFromTools" -> { showOpenFileSelector(Constants.INTENT_MAIN_QR_OPEN_IMAGE); Unit }
            else -> when (com.fairuniversal.offlineotp.ui.portable.VaultSurfaceCatalogue.toolKey(key)) {
                VaultTool.EXPORT_ENCRYPTED.name -> launchBackupTool(Constants.INTENT_BACKUP_SAVE_DOCUMENT_CRYPT)
                VaultTool.RESTORE_ENCRYPTED.name -> launchBackupTool(Constants.INTENT_BACKUP_OPEN_DOCUMENT_CRYPT)
                VaultTool.EXPORT_ARCHIVES.name -> openArchiveExportDialog()
                VaultTool.EXPORT_PASSWORDS.name -> requestPasswordCsvExport(null)
                VaultTool.EXPORT_EMAIL.name -> chooseEmailExport()
                VaultTool.EXPORT_THUNDERBIRD.name -> chooseThunderbirdExport()
                VaultTool.EXPORT_SSHBOSS.name -> chooseSshBossExport()
                VaultTool.IMPORT_URI.name -> openUriImportDialog()
                VaultTool.IMPORT_PASSWORDS.name -> choosePasswordImport()
                VaultTool.IMPORT_EMAIL.name -> chooseEmailImport()
                VaultTool.IMPORT_THUNDERBIRD.name -> chooseThunderbirdImport()
                VaultTool.IMPORT_SSHBOSS.name -> chooseSshBossImport()
                VaultTool.BACKUP_TIMESTAMP.name -> toggleBackupTimestamp()
                VaultTool.AUTOMATIC_BACKUP.name -> openAutomaticBackupDialog()
                else -> Unit
            }
        }
    }

    /** Flips the stored "timestamp backup filenames" flag; the tools bar and the backups page share it. */
    internal fun toggleBackupTimestamp() {
        val saved = AppPreferences.getDefaultSharedPreferences(this).edit()
            .putBoolean(getString(R.string.settings_key_backup_append_date_time),
                !settings!!.getIsAppendingDateTimeToBackups()).commit()
        if (!saved) showVaultFeedback(R.string.backup_timestamp_save_failed)
    }

    internal fun launchPreferencesTool(action: Int) {
        if (VaultSession.getKey() == null || isFinishing()) return
        startActivityForResult(Intent(this, SettingsActivity::class.java)
            .putExtra(Constants.EXTRA_VAULT_TOOL_ACTION, action)
            .putExtra(Constants.EXTRA_VAULT_TOOL_GENERATION, VaultSession.generation().toString()),
            Constants.INTENT_MAIN_SETTINGS)
    }

    /** Refresh the visible search/category projection after a document import or restore. */
    fun refreshEntryProjection() {
        adapter?.refreshSearch()
    }

    public override fun onUserInteraction() {
        super.onUserInteraction()
        restartInactivityTimer()
    }

    /** The screen translates preferences to policy; the timer owns only scheduling. */
    internal fun restartInactivityTimer() {
        val timers = screenTimers ?: return
        timers.restartInactivity(relockInactivityDelayMillis())
    }

    /** Zero when inactivity relocking is not configured; the timer treats it as disabled. */
    private fun relockInactivityDelayMillis(): Long {
        if (settings!!.getAuthMethod() == AuthMethod.NONE || !settings!!.getAuthInactivity())
            return 0L
        return 1000L * settings!!.getAuthInactivityDelay()
    }

    /** True when the idle deadline passed while the screen could not run the timer callback. */
    internal fun inactivityRelockExpired(): Boolean {
        val timers = screenTimers ?: return false
        // Inspect the armed deadline, not preferences that a slow settings write may have just changed.
        return timers.hasInactivityExpired()
    }

    internal val emailExport = PendingPlaintextExport()
    internal var emailImportPendingUri: Uri? = null
    internal var emailImportPrompt: ComposeDialogHost? = null
    internal var passwordImportPrompt: ComposeDialogHost? = null
    private var autoTimePrompt: ComposeDialogHost? = null
    internal var emailImportBytes: ByteArray? = null
    internal var emailExportSelectionDialog: ComposeDialogHost? = null

    /** Locks the app when it is sent to the background (if enabled). */
    private inner class ProcessLifecycleObserver : DefaultLifecycleObserver {
        override fun onStop(owner: LifecycleOwner) {
            // No key is loaded while the system device-credential challenge is pending.
            if (settings!!.getRelockOnBackground() &&
                    !(authenticationPending && settings!!.getAuthMethod() == AuthMethod.DEVICE))
                VaultSession.lock(SessionLockReason.BACKGROUND)
        }
    }

    /**
     * The pages drawn over the frame, top-most first.
     *
     * This list is the frame's page stack. A page that joins it is opened by its own host and closed
     * here; nothing else in this activity needs to know which page is up. Settings and backup
     * flows remain separate activities.
     */
    private fun openPages(): List<VaultPageHost> = listOfNotNull(aboutPageHost, hardwarePageHost)

    /** The vault is already revoked before this screen replaces it. No retry or secret input exists. */
    private fun showTerminalAuthenticationFailure() {
        terminalAuthenticationFailure = true
        requireAuthentication = false
        composeVaultView?.clear()
        setContentView(com.fairuniversal.offlineotp.ui.host.TerminalFailureComposeView(this,
            getString(R.string.auth_activity_title), getString(R.string.toast_auth_failed_fatal),
            getString(R.string.button_ok)) { finishAndRemoveTask() })
    }

    /** Back closes the page on top first; the frame keeps its own behaviour once nothing covers it. */
    override fun onBackPressed() {
        if (dismissComposeDialogOnBack()) return
        if (terminalAuthenticationFailure) { finishAndRemoveTask(); return }
        val top = openPages().firstOrNull { it.isOpen }
        if (top != null) {
            top.close()
            return
        }
        super.onBackPressed()
    }

    override fun onStop() {
        hardwarePageHost?.stop()
        super.onStop()
    }

    override fun onDestroy() {
        for (page in openPages()) page.close()
        hardwarePageHost = null
        aboutPageHost = null
        clearVaultFeedbackTimer()
        dismissPendingImport()
        dismissMigrationImport()
        clearPasswordImportState()
        clearThunderbirdImportState()
        clearEmailImportState()
        dismissTransientPrompts()
        vaultUnavailablePrompt?.dismiss()
        vaultUnavailablePrompt = null
        settings!!.unregisterPreferenceChangeListener(this)
        ProcessLifecycleOwner.get().lifecycle.removeObserver(processObserver)
        adapter?.lockEntries()
        screenTimers?.close()
        if (isFinishing()) {
            if (passwordExportDigest != null && passwordPendingUri != null)
                StorageAccessHelper.deleteContentFile(this, passwordPendingUri)
            if (thunderbirdExport.staged && thunderbirdPendingUri != null)
                StorageAccessHelper.deleteContentFile(this, thunderbirdPendingUri)
            composeVaultView?.clearSshBossImport()
            sshBossExport.clear()
            VaultSession.lock()
        }
        super.onDestroy()
    }

    override fun shouldDestroyOnScreenOff(): Boolean {
        return false
    }

    companion object {
        private const val STATE_PENDING_BACKUP_ACTION = "pending_backup_action"
        private const val STATE_PENDING_BACKUP_URI = "pending_backup_uri"
        private const val STATE_PENDING_BACKUP_REPLACE = "pending_backup_replace"
        private const val STATE_AUTH_PENDING = "main_auth_pending"
        private const val STATE_AUTH_GENERATION = "main_auth_generation"
        private const val STATE_INTRO_PENDING = "main_intro_pending"
        private const val STATE_INTRO_GENERATION = "main_intro_generation"
        private const val INVALID_BACKUP_ACTION = -1

        /** The saved category when no chip was selected; a category ordinal otherwise. */
        private const val STATE_ENTRY_CATEGORY = "entry_category"
        private const val NO_CATEGORY = -1
        private const val INTENT_SCAN_QR = "com.fairuniversal.offlineotp.intent.SCAN_QR"
        private const val INTENT_IMPORT_QR = "com.fairuniversal.offlineotp.intent.IMPORT_QR"
        private const val INTENT_ENTER_DETAILS = "com.fairuniversal.offlineotp.intent.ENTER_DETAILS"

        /** Duration of token progress bar animations, scaled by the system animator duration scale. */
        @JvmField
        var animatorDuration: Long = 1000
    }
}
