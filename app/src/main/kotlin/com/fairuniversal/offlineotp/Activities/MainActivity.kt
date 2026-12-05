package com.fairuniversal.offlineotp.Activities

import com.fairuniversal.offlineotp.ui.host.SingleChoiceSelectionComposeView
import com.fairuniversal.offlineotp.ui.AndroidSharedProgressStrings

import android.widget.FrameLayout
import android.view.ViewGroup
import com.fairuniversal.offlineotp.View.AndroidIssuerArtwork
import com.fairuniversal.offlineotp.View.AndroidCardCommand
import com.fairuniversal.offlineotp.Utilities.applyTagBehavior
import com.fairuniversal.offlineotp.ui.vault.VaultComposeView
import com.fairuniversal.offlineotp.ui.vault.VaultActions
import com.fairuniversal.offlineotp.ui.vault.VaultAppearance
import com.fairuniversal.offlineotp.ui.vault.VaultEntryKind
import com.fairuniversal.offlineotp.ui.AndroidEmailDialogStrings
import com.fairuniversal.offlineotp.ui.AndroidEmailImportStrings
import com.fairuniversal.offlineotp.ui.AndroidUriImportStrings
import com.fairuniversal.offlineotp.ui.AndroidArchiveExportStrings
import com.fairuniversal.offlineotp.ui.AndroidPasswordExportStrings
import com.fairuniversal.offlineotp.ui.AndroidAutoLockStrings
import com.fairuniversal.offlineotp.ui.AndroidStorageLocationStrings
import com.fairuniversal.offlineotp.ui.AndroidPasswordChangeStrings
import com.fairuniversal.offlineotp.ui.AndroidSharedThumbnailPickerStrings
import com.fairuniversal.offlineotp.ui.AndroidSharedEmailAccountStrings
import com.fairuniversal.offlineotp.ui.AndroidSharedPasswordImportStrings
import com.fairuniversal.offlineotp.ui.AndroidLinScpExportStrings
import com.fairuniversal.offlineotp.ui.AndroidLinScpImportStrings
import com.fairuniversal.offlineotp.ui.AndroidVaultStrings
import com.fairuniversal.offlineotp.ui.host.VaultToolsComposeView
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
import android.animation.ObjectAnimator
import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import com.fairuniversal.offlineotp.Utilities.AppPreferences
import android.provider.Settings as AndroidSettings
import android.text.TextUtils
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewTreeObserver
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.LinearInterpolator
import android.widget.AdapterView
import android.widget.CheckedTextView
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.widget.SearchView
import androidx.appcompat.widget.Toolbar
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner

import com.google.zxing.integration.android.IntentIntegrator
import com.google.android.material.tabs.TabLayout
import com.leinardi.android.speeddial.FabWithLabelView
import com.leinardi.android.speeddial.SpeedDialView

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
import com.fairuniversal.offlineotp.Utilities.Constants.SortMode
import com.fairuniversal.offlineotp.Utilities.AuthenticationResultPolicy
import com.fairuniversal.offlineotp.Utilities.BrowserPasswordCsv
import com.fairuniversal.offlineotp.Utilities.EmailMaterial
import com.fairuniversal.offlineotp.Utilities.LinScpCredentials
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
import com.fairuniversal.offlineotp.Utilities.SessionLockReason
import com.fairuniversal.offlineotp.Utilities.TokenCalculator
import com.fairuniversal.offlineotp.Utilities.VaultReadResult
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.Utilities.applyAutoLockSettings
import com.fairuniversal.offlineotp.Utilities.applyCardDisplaySelection
import com.fairuniversal.offlineotp.Utilities.currentAutoLockSeconds
import com.fairuniversal.offlineotp.Utilities.currentCardDisplaySelection
import com.fairuniversal.offlineotp.Utilities.setSearchValues
import com.fairuniversal.offlineotp.View.AndroidVaultController
import com.fairuniversal.offlineotp.View.TagsAdapter

import java.util.Arrays
import java.util.HashMap
import java.util.Locale

import javax.crypto.SecretKey
import com.fairuniversal.offlineotp.domain.AccountName

/** Main screen displaying the OTP entry list, search, tag drawer, and authentication flow. */
open class MainActivity : BaseActivity(), SharedPreferences.OnSharedPreferenceChangeListener {

    private var adapter: AndroidVaultController? = null
    private var speedDial: SpeedDialView? = null
    private var passwordImportPending = false
    private var passwordImportBytes: ByteArray? = null
    private var passwordImportPreview: List<Entry>? = null
    private var passwordExportName: String? = null
    private var passwordExportDigest: String? = null
    private var passwordPendingUri: Uri? = null
    /**
     * A browser-CSV export waiting for the user to pick a document. Unlike the archive export,
     * which re-reads and re-digests the entry when the picker returns, this holds the already
     * serialised bytes: several entries are exported together, so there is no single entry to
     * re-authorise against, and re-serialising would read every secret a second time.
     */
    private var passwordCsvExportPending: ByteArray? = null
    private var passwordCsvExportGeneration: Long = -1L
    private var thunderbirdPendingUri: Uri? = null
    private var thunderbirdImportPrompt: ComposeDialogHost? = null
    private var thunderbirdImportPreview: List<Entry>? = null
    private var thunderbirdExportPending: ByteArray? = null
    private var thunderbirdExportGeneration: Long = -1L
    private var thunderbirdExportSelectionDialog: ComposeDialogHost? = null
    private var passwordExportPrompt: ComposeDialogHost? = null
    private var toolsPrompt: ComposeDialogHost? = null
    private var storagePrompt: ComposeDialogHost? = null
    private var usedTokensPrompt: ComposeDialogHost? = null
    private var uriImportPrompt: ComposeDialogHost? = null
    private var vaultUnavailablePrompt: ComposeDialogHost? = null
    private var cardDisplayPrompt: ComposeDialogHost? = null
    private var searchFieldsPrompt: ComposeDialogHost? = null
    private var autoLockPrompt: ComposeDialogHost? = null
    private var passwordChangePrompt: ComposeDialogHost? = null
    private var activePasswordChangeTask: UiBasedBackgroundTask<*>? = null
    private var linScpPendingUri: Uri? = null
    private var linScpExportPending: ByteArray? = null
    private var linScpExportGeneration: Long = -1L
    private var sortMenu: MenuItem? = null
    private var searchMenu: MenuItem? = null
    private var composeVaultView: VaultComposeView? = null
    private var composeVaultGeneration: Long = -1L
    private var composeVaultAppearance: VaultAppearance? = null

    private var encryptionType: EncryptionType = EncryptionType.KEYSTORE
    private var requireAuthentication = false
    private var authenticationPending = false
    private var authenticationGeneration: Long = 0
    private var pendingBackupActionCode: Int? = null
    private var pendingBackupUri: Uri? = null
    private var pendingBackupReplace = false
    private var pendingImport: PendingEntryImport? = null
    private var activeImportDialog: ComposeDialogHost? = null
    private var migrationCollector: MigrationBatchCollector? = null
    private var pendingMigrationImport: PendingMigrationImport? = null
    private var activeMigrationDialog: ComposeDialogHost? = null
    private var awaitingMigrationQr = false
    private val processObserver = ProcessLifecycleObserver()

    private var recreateActivity = false
    private var focusSearchOnCreate = false

    private var screenTimers: ScreenTimerController? = null

    private var tagsDrawerLayout: DrawerLayout? = null
    private var tagsDrawerListView: ListView? = null
    private var tagsDrawerAdapter: TagsAdapter? = null
    private var tagsToggle: ActionBarDrawerToggle? = null
    private var filterString: String? = null

    private var progressBar: ProgressBar? = null
    private var emptyListView: TextView? = null
    private var timeoutAnimator: ObjectAnimator? = null

    private fun scanQRCode() {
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
        if (authenticationPending) return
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
        VaultSession.fail(com.fairuniversal.offlineotp.Utilities.SessionFailure.VAULT_UNAVAILABLE)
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
            confirmLabel = getString(android.R.string.ok),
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

    private fun deliverBackupFeedback() {
        val pending = pendingBackupNotice ?: return
        if (!VaultSession.isCurrent(pending.first)) { pendingBackupNotice = null; return }
        val key = VaultSession.getKey() ?: return
        if (composeVaultView == null || composeVaultGeneration != pending.first || adapter?.encryptionKey !== key) return
        pendingBackupNotice = null
        showVaultFeedback(pending.second)
    }

    private val feedbackHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var feedbackExpiry: Runnable? = null

    private fun clearVaultFeedbackTimer() {
        feedbackExpiry?.let { feedbackHandler.removeCallbacks(it) }
        feedbackExpiry = null
    }

    private fun showVaultFeedback(messageId: Int, expectedGeneration: Long = composeVaultGeneration) =
        showVaultFeedback(getString(messageId), expectedGeneration)

    private fun showVaultFeedback(message: String, expectedGeneration: Long = composeVaultGeneration) {
        if (!VaultSession.isCurrent(expectedGeneration)) return
        val key = VaultSession.getKey() ?: return
        if (isFinishing() || adapter?.encryptionKey !== key ||
            !VaultSession.isCurrent(composeVaultGeneration)) return
        val page = composeVaultView ?: return
        clearVaultFeedbackTimer()
        val revision = page.showNotice(message)
        val expiry = Runnable { page.dismissNotice(revision) }
        feedbackExpiry = expiry
        feedbackHandler.postDelayed(expiry, 5000L)
    }

    override fun onVaultLocked() {
        pendingBackupNotice = null
        clearVaultFeedbackTimer()
        thunderbirdExportPending?.fill(0)
        thunderbirdExportPending = null
        thunderbirdExportGeneration = -1L
        thunderbirdPendingUri = null
        clearThunderbirdImportState()
        thunderbirdExportSelectionDialog?.dismiss()
        thunderbirdExportSelectionDialog = null
        passwordExportPrompt?.dismiss()
        passwordExportPrompt = null
        toolsPrompt?.dismiss()
        toolsPrompt = null
        storagePrompt?.dismiss()
        storagePrompt = null
        usedTokensPrompt?.dismiss()
        usedTokensPrompt = null
        uriImportPrompt?.dismiss()
        uriImportPrompt = null
        cardDisplayPrompt?.dismiss()
        cardDisplayPrompt = null
        searchFieldsPrompt?.dismiss()
        searchFieldsPrompt = null
        autoLockPrompt?.dismiss()
        autoLockPrompt = null
        cancelActivePasswordChangeTask()
        passwordChangePrompt?.dismiss()
        passwordChangePrompt = null
        passwordCsvExportPending?.fill(0)
        passwordCsvExportPending = null
        passwordCsvExportGeneration = -1L
        composeVaultView?.clearLinScpImport()
        linScpPendingUri = null
        linScpExportPending?.fill(0)
        linScpExportPending = null
        linScpExportGeneration = -1L
        emailExportPending?.fill(0)
        emailExportPending = null
        emailExportGeneration = -1L
        emailImportBytes?.fill(0)
        emailImportBytes = null
        emailImportPrompt?.dismiss()
        emailImportPrompt = null
        clearPasswordImportState()
        passwordImportPrompt?.dismiss()
        passwordImportPrompt = null
        autoTimePrompt?.dismiss()
        autoTimePrompt = null
        emailExportSelectionDialog?.dismiss()
        emailExportSelectionDialog = null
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
            resumeLinScpOperation()
        }
    }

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

    /** Keep TalkBack traversal inside the expanded add menu and restore it when it closes. */
    private fun setSpeedDialAccessibility(menuOpen: Boolean) {
        val backgroundImportance = if (menuOpen) View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            else View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        findViewById<View>(R.id.main_app_bar)?.setImportantForAccessibility(backgroundImportance)
        findViewById<View>(R.id.main_content)?.setImportantForAccessibility(backgroundImportance)

        val overlay = findViewById<View>(R.id.speedDialOverlay) ?: return
        overlay.setImportantForAccessibility(if (menuOpen)
            View.IMPORTANT_FOR_ACCESSIBILITY_YES else View.IMPORTANT_FOR_ACCESSIBILITY_NO)
        overlay.contentDescription = if (menuOpen) getString(R.string.button_close_menu) else null
    }

    /** Request accessibility focus on the first visible action when the menu expands. */
    private fun focusFirstSpeedDialAction(dial: SpeedDialView) {
        val firstActionId = dial.getActionItems().firstOrNull()?.getId() ?: return
        val actionButton = dial.findViewById<FabWithLabelView>(firstActionId)?.getFab() ?: return
        actionButton.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
    }

    /** Anchor the main FAB at the bottom after expansion; shorter screens can scroll to the rest. */
    private fun prepareExpandedSpeedDial(dial: SpeedDialView) {
        val scroll = findViewById<ScrollView>(R.id.speedDialScroll) ?: return
        val observer = scroll.viewTreeObserver
        observer.addOnGlobalLayoutListener(object : ViewTreeObserver.OnGlobalLayoutListener {
            override fun onGlobalLayout() {
                // A detached view's observer can be replaced when it attaches, transferring
                // this listener. Remove it from the current observer as well as the original.
                val currentObserver = scroll.viewTreeObserver
                if (currentObserver.isAlive) currentObserver.removeOnGlobalLayoutListener(this)
                if (observer !== currentObserver && observer.isAlive)
                    observer.removeOnGlobalLayoutListener(this)
                if (dial.isOpen()) {
                    scroll.scrollTo(0, dial.height)
                    focusFirstSpeedDialAction(dial)
                }
            }
        })
    }

    private fun restoreSortMode() {
        val currentAdapter = adapter
        if (settings != null && currentAdapter != null) {
            val mode = settings!!.getSortMode()
            currentAdapter.setSortMode(mode)

        }
    }

    private fun saveSortMode(mode: SortMode) {
        settings?.setSortMode(mode)
    }

    /** Loads the entries into the adapter and refreshes the tag drawer. */
    private fun populateAdapter() {
        val currentAdapter = adapter ?: return
        if (!currentAdapter.loadEntries()) {
            vaultUnavailable()
            return
        }
        tagsDrawerAdapter?.setTags(TagsAdapter.createTagsMap(currentAdapter.getEntries(), settings!!))
        // The drawer rows carry their entry counts (#994); setTags() only replaces the rows, so the
        // counts have to be pushed here as well or they stay empty until the first entry mutation.
        tagsDrawerAdapter?.setTagCounts(currentAdapter.getTagCounts())
        currentAdapter.filterByTags(tagsDrawerAdapter?.getActiveTags() ?: ArrayList())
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
                confirmLabel = getString(android.R.string.ok),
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

        if (savedInstanceState != null) {
            passwordImportPending = savedInstanceState.getBoolean("password_import_pending", false)
            passwordExportName = savedInstanceState.getString("password_export_name")
            passwordExportDigest = savedInstanceState.getString("password_export_digest")
            passwordPendingUri = savedInstanceState.getParcelable("password_pending_uri")
            thunderbirdPendingUri = savedInstanceState.getParcelable("thunderbird_pending_uri")
            linScpPendingUri = savedInstanceState.getParcelable("linscp_pending_uri")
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

        setContentView(R.layout.activity_main)

        val toolbar = requireNotNull(findViewById<Toolbar>(R.id.toolbar))
        setSupportActionBar(toolbar)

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

        val dial = requireNotNull(findViewById<SpeedDialView>(R.id.speedDial))
        speedDial = dial
        dial.inflate(R.menu.menu_fab)

        dial.getMainFab().contentDescription = getString(R.string.button_add)

        dial.setOnActionSelectedListener { speedDialActionItem ->
            if (VaultSession.getKey() == null) return@setOnActionSelectedListener false
            val actionId = speedDialActionItem.getId()

            if (actionId == R.id.fabScanQR)
                scanQRCode()
            else if (actionId == R.id.fabEnterDetails)
                showSharedCreation()
            else if (actionId == R.id.fabAddSecureNote)
                showSharedCreation(Entry.OTPType.NOTE)
            else if (actionId == R.id.fabAddSshKey)
                showSharedCreation(Entry.OTPType.SSH_KEY)
            else if (actionId == R.id.fabImportPasswords)
                choosePasswordImport()
            else if (actionId == R.id.fabExportPasswords)
                requestPasswordCsvExport(null)
            else if (actionId == R.id.fabImportThunderbird)
                chooseThunderbirdImport()
            else if (actionId == R.id.fabExportThunderbird)
                chooseThunderbirdExport()
            else if (actionId == R.id.fabImportLinScp)
                chooseLinScpImport()
            else if (actionId == R.id.fabExportLinScp)
                chooseLinScpExport()
            else if (actionId == R.id.fabAddEmail)
                adapter?.openEmailCreation()
            else if (actionId == R.id.fabImportEmail)
                chooseEmailImport()
            else if (actionId == R.id.fabExportEmail)
                chooseEmailExport()
            else if (actionId == R.id.fabScanQRFromImage)
                showOpenFileSelector(Constants.INTENT_MAIN_QR_OPEN_IMAGE)

            false
        }

        dial.setOnChangeListener(object : SpeedDialView.OnChangeListener {
            override fun onMainActionSelected(): Boolean {
                return false
            }

            override fun onToggleChanged(isOpen: Boolean) {
                if (isOpen) {
                    dial.getMainFab().contentDescription = getString(R.string.button_close_menu)
                } else {
                    dial.getMainFab().contentDescription = getString(R.string.button_add)
                }
                setSpeedDialAccessibility(isOpen)
                if (isOpen) prepareExpandedSpeedDial(dial)
            }
        })
        // SpeedDialView may restore its expanded state before this listener is installed.
        setSpeedDialAccessibility(dial.isOpen())
        if (dial.isOpen()) prepareExpandedSpeedDial(dial)

        progressBar = requireNotNull(findViewById<ProgressBar>(R.id.progressBar))
        emptyListView = requireNotNull(findViewById<TextView>(R.id.emptyListView))

        val drawerAdapter = TagsAdapter(this, HashMap<String, Boolean?>())
        tagsDrawerAdapter = drawerAdapter
        val cardAdapter = AndroidVaultController(this, drawerAdapter, object : AndroidVaultController.Changes {
            override fun changed() { publishComposeVault(); hideProgressBar() }
            override fun itemChanged(position: Int) = changed()
            override fun itemMoved(from: Int, to: Int) = changed()
            override fun itemRemoved(position: Int) = changed()
        })
        adapter = cardAdapter
        val categories = requireNotNull(findViewById<TabLayout>(R.id.entry_categories))
        listOf(R.string.tab_otp, R.string.tab_notes, R.string.tab_ssh_keys, R.string.tab_passwords, R.string.tab_email)
            .forEach { categories.addTab(categories.newTab().setText(getString(it))) }
        categories.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                val category = EntryListPresentation.Category.entries.getOrNull(tab.position) ?: return
                cardAdapter.setCategory(category)
            }
            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })
        val selectedCategory = savedInstanceState?.getInt("entry_category", 0) ?: 0
        categories.getTabAt(selectedCategory)?.select()
        cardAdapter.setCategory(EntryListPresentation.Category.entries.getOrElse(selectedCategory) { EntryListPresentation.Category.OTP })
        NotificationHelper.initializeNotificationChannels(this)
        restoreSortMode()

        var durationScale = AndroidSettings.Global.getFloat(getContentResolver(),
            AndroidSettings.Global.ANIMATOR_DURATION_SCALE, 0f)
        if (durationScale == 0f)
            durationScale = 1f

        animatorDuration = (1000 / durationScale).toLong()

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

        setupDrawer()

        if (savedInstanceState != null) {
            setFilterString(savedInstanceState.getString("filterString", ""))
        }

        // These views are retained only as compatibility engines; shared Compose owns the screen.
        speedDial?.close()
        setSpeedDialAccessibility(false)
        findViewById<DrawerLayout>(R.id.drawer_layout)?.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED)
        findViewById<View>(R.id.main_app_bar)?.visibility = View.GONE
        findViewById<View>(R.id.speedDialScroll)?.visibility = View.GONE
        findViewById<View>(R.id.speedDialOverlay)?.visibility = View.GONE
        findViewById<View>(R.id.speedDial)?.visibility = View.GONE
        findViewById<View>(R.id.fab_main_layout)?.visibility = View.GONE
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
                            importPreviewText(entry), android.R.string.ok, R.string.toast_intent_creation_failed)
                        parsedEntry = null // The confirmation owns the entry until it is consumed or dismissed.
                    } catch (_: Exception) {
                        parsedEntry?.destroy()
                        showVaultFeedback(R.string.toast_intent_creation_failed)
                    }
                }
            }
        }
    }

    /**
     * The confirmation text for an externally supplied entry: the account plus the parameters that
     * change its codes, so the user can see what is about to be added before it is committed.
     */
    private fun importPreviewText(entry: Entry): String {
        val details = if (entry.getType() == Entry.OTPType.MOTP)
            getString(R.string.security_import_motp_details)
        else
            getString(R.string.security_import_details, entry.getType().name,
                entry.getDigits(), entry.getAlgorithm().name)
        val lines = arrayListOf(entry.getIssuer() ?: "", entry.getLabel() ?: "", details)
        if (entry.hasNonDefaultTokenStep())
            lines.add(getString(R.string.security_import_period, entry.getTokenStepSeconds()))
        return lines.filter { it.isNotEmpty() }.joinToString("\n")
    }

    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        tagsToggle?.syncState()
    }

    // Controls for the updater background task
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

        if (isFinishing() || authenticationPending || introPending) return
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
        launchPendingBackupActionIfReady()
        resumePasswordOperation()
    }

    public override fun onPause() {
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
        outState.putString("filterString", filterString)
        outState.putInt("entry_category", findViewById<TabLayout>(R.id.entry_categories)?.selectedTabPosition ?: 0)
        outState.putBoolean("password_import_pending", passwordImportPending)
        outState.putString("password_export_name", passwordExportName)
        outState.putString("password_export_digest", passwordExportDigest)
        outState.putParcelable("password_pending_uri", passwordPendingUri)
        outState.putParcelable("thunderbird_pending_uri", thunderbirdPendingUri)
        outState.putParcelable("linscp_pending_uri", linScpPendingUri)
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
        } else if (key == getString(R.string.settings_key_sort_mode)) {
            val mode = settings!!.getSortMode()
            if (adapter?.getSortMode() != mode) {
                adapter?.setSortMode(mode)
                invalidateOptionsMenu()
            }
        } else if (key == getString(R.string.settings_key_tap_single) ||
                key == getString(R.string.settings_key_tap_double) ||
                key == getString(R.string.settings_key_theme) ||
                key == getString(R.string.settings_key_lang) ||
                key == getString(R.string.settings_key_enable_screenshot) ||
                key == getString(R.string.settings_key_hide_in_app_switcher) ||
                key == getString(R.string.settings_key_tag_functionality) ||
                key == getString(R.string.settings_key_label_highlight_token) ||
                key == getString(R.string.settings_key_card_layout) ||
                key == getString(R.string.settings_key_theme_mode) ||
                key == getString(R.string.settings_key_theme_black_auto) ||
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
            awaitingMigrationQr = false
            if (result.getContents() != null) {
                addQRCode(result.getContents())
            } else if (wasAwaiting) {
                showMigrationProgress()
            }
        } else if (requestCode == Constants.INTENT_MAIN_BACKUP) {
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
                    refreshTags()
                }
                acceptBackupFeedback(intent)
                launchPendingBackupActionIfReady()
            }
        } else if (requestCode == Constants.INTENT_MAIN_SETTINGS && resultCode == RESULT_OK) {
            val encryptionChanged = intent != null &&
                    intent.getBooleanExtra(Constants.EXTRA_SETTINGS_ENCRYPTION_CHANGED, false)
            if (encryptionChanged) {
                val key = VaultSession.getKey()
                if (key != null) adapter?.encryptionKey = key
                else requireAuthentication = true
            }
            invalidateOptionsMenu()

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
                Toast.makeText(getBaseContext(), R.string.toast_auth_failed_fatal, Toast.LENGTH_LONG).show()
                finishAndRemoveTask()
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
            }
        } else if (requestCode == Constants.INTENT_MAIN_EMAIL_IMPORT) {
            if (resultCode == RESULT_OK && intent?.data?.getScheme() == "content") {
                emailImportPendingUri = intent.data
                resumeEmailImport()
            }
        } else if (requestCode == Constants.INTENT_MAIN_EMAIL_EXPORT) {
            if (resultCode == RESULT_OK && intent?.data?.getScheme() == "content") saveEmailExport(intent.data!!)
            else { emailExportPending?.fill(0); emailExportPending = null; emailExportGeneration = -1L }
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
            else { passwordCsvExportPending?.fill(0); passwordCsvExportPending = null; passwordCsvExportGeneration = -1L }
        } else if (requestCode == Constants.INTENT_MAIN_THUNDERBIRD_IMPORT) {
            if (resultCode == RESULT_OK && intent?.data?.getScheme() == "content") {
                thunderbirdPendingUri = intent.data
                resumeThunderbirdOperation()
            }
        } else if (requestCode == Constants.INTENT_MAIN_THUNDERBIRD_EXPORT) {
            if (resultCode == RESULT_OK && intent?.data?.getScheme() == "content") saveThunderbirdExport(intent.data!!)
            else { thunderbirdExportPending?.fill(0); thunderbirdExportPending = null; thunderbirdExportGeneration = -1L }
        } else if (requestCode == Constants.INTENT_MAIN_LINSCP_IMPORT) {
            if (resultCode == RESULT_OK && intent?.data?.getScheme() == "content") {
                linScpPendingUri = intent.data
                resumeLinScpOperation()
            }
        } else if (requestCode == Constants.INTENT_MAIN_LINSCP_EXPORT) {
            if (resultCode == RESULT_OK && intent?.data?.getScheme() == "content") saveLinScpExport(intent.data!!)
            else { linScpExportPending?.fill(0); linScpExportPending = null; linScpExportGeneration = -1L }
        } else if (requestCode == Constants.INTENT_MAIN_QR_OPEN_IMAGE) {
            val wasAwaiting = awaitingMigrationQr
            awaitingMigrationQr = false
            val scanGeneration = VaultSession.generation()
            var scanFailure: Int? = null
            val contents = if (resultCode == RESULT_OK && intent != null)
                ScanQRCodeFromFile.scanQRImageReporting(this, intent.data) { scanFailure = it } else null
            if (contents != null) addQRCode(contents)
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

    private fun updateDynamicMenuItems(menu: Menu) {
        val currentSettings = settings
        menu.findItem(R.id.action_auto_lock)?.setVisible(currentSettings?.getAuthMethod() != AuthMethod.NONE)
        menu.findItem(R.id.action_change_password)?.setVisible(
            currentSettings?.getEncryption() == EncryptionType.PASSWORD &&
                currentSettings.getAuthMethod() == AuthMethod.PASSWORD
        )
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        getMenuInflater().inflate(R.menu.menu_main, menu)
        updateDynamicMenuItems(menu)

        sortMenu = requireNotNull(menu.findItem(R.id.menu_sort))

        val currentAdapter = adapter
        if (currentAdapter != null) {
            val mode = currentAdapter.getSortMode()

            if (mode == SortMode.UNSORTED) {
                sortMenu?.setIcon(R.drawable.ic_sort_inverted_white)
                menu.findItem(R.id.menu_sort_none)?.setChecked(true)
            } else if (mode == SortMode.ISSUER) {
                sortMenu?.setIcon(R.drawable.ic_sort_inverted_label_white)
                menu.findItem(R.id.menu_sort_issuer)?.setChecked(true)
            } else if (mode == SortMode.LABEL) {
                sortMenu?.setIcon(R.drawable.ic_sort_inverted_label_white)
                menu.findItem(R.id.menu_sort_label)?.setChecked(true)
            } else if (mode == SortMode.LAST_USED) {
                sortMenu?.setIcon(R.drawable.ic_sort_inverted_time_white)
                menu.findItem(R.id.menu_sort_last_used)?.setChecked(true)
            } else if (mode == SortMode.MOST_USED) {
                sortMenu?.setIcon(R.drawable.ic_sort_inverted_time_white)
                menu.findItem(R.id.menu_sort_most_used)?.setChecked(true)
            }
        }

        val menuSearch = requireNotNull(menu.findItem(R.id.menu_search))
        searchMenu = menuSearch
        val searchView = menuSearch.getActionView() as SearchView
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                return false
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                setFilterString(newText ?: "")
                return false
            }
        })

        menuSearch.setOnActionExpandListener(object : MenuItem.OnActionExpandListener {
            override fun onMenuItemActionExpand(menuItem: MenuItem): Boolean {
                speedDial?.visibility = View.GONE
                sortMenu?.setVisible(false)
                return true
            }

            override fun onMenuItemActionCollapse(menuItem: MenuItem): Boolean {
                speedDial?.visibility = View.VISIBLE


                sortMenu?.setVisible(true)

                return true
            }
        })

        if (focusSearchOnCreate) {
            menuSearch.expandActionView()
            focusSearchOnCreate = false
        }

        return true
    }

    /** Expands the search view (deferred to the next menu creation if needed). */
    private fun focusSearchMenu() {
        val menu = searchMenu
        if (menu != null)
            menu.expandActionView()
        else
            focusSearchOnCreate = true
    }

    /** Applies the search text, or the tag filter when the search is empty. */
    private fun setFilterString(newText: String) {
        val currentAdapter = adapter ?: return
        currentAdapter.setSearchQuery(newText)
        filterString = newText
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        val id = item.getItemId()

        if (id == R.id.action_tools) {
            openVaultToolsDialog()
            return true
        } else if (id == R.id.action_backup) {
            val backupIntent = Intent(this, BackupActivity::class.java)
            if (VaultSession.getKey() == null) return true
            startActivityForResult(backupIntent, Constants.INTENT_MAIN_BACKUP)
        } else if (id == R.id.action_hardware) {
            if (VaultSession.getKey() == null) return true
            startActivity(Intent(this, HardwareKeyActivity::class.java))
            return true
        } else if (id == R.id.action_card_display) {
            if (VaultSession.getKey() == null) return true
            openCardDisplayDialog()
            return true
        } else if (id == R.id.action_search_fields) {
            if (VaultSession.getKey() == null) return true
            openSearchFieldsDialog()
            return true
        } else if (id == R.id.action_auto_lock) {
            if (VaultSession.getKey() == null) return true
            openAutoLockDialog()
            return true
        } else if (id == R.id.action_change_password) {
            if (VaultSession.getKey() == null) return true
            openPasswordChangeDialog()
            return true
        } else if (id == R.id.action_settings) {
            val settingsIntent = Intent(this, SettingsActivity::class.java)
            if (VaultSession.getKey() == null) return true
            startActivityForResult(settingsIntent, Constants.INTENT_MAIN_SETTINGS)
        } else if (id == R.id.action_about) {
            val aboutIntent = Intent(this, AboutActivity::class.java)
            startActivity(aboutIntent)
            return true
        } else if (id == R.id.menu_sort_none) {
            item.setChecked(true)
            sortMenu?.setIcon(R.drawable.ic_sort_inverted_white)
            saveSortMode(SortMode.UNSORTED)
            if (adapter != null) {
                adapter!!.setSortMode(SortMode.UNSORTED)
            }
        } else if (id == R.id.menu_sort_issuer) {
            item.setChecked(true)
            sortMenu?.setIcon(R.drawable.ic_sort_inverted_label_white)
            saveSortMode(SortMode.ISSUER)
            if (adapter != null) {
                adapter!!.setSortMode(SortMode.ISSUER)
            }
        } else if (id == R.id.menu_sort_label) {
            item.setChecked(true)
            sortMenu?.setIcon(R.drawable.ic_sort_inverted_label_white)
            saveSortMode(SortMode.LABEL)
            if (adapter != null) {
                adapter!!.setSortMode(SortMode.LABEL)
            }
        } else if (id == R.id.menu_sort_last_used) {
            item.setChecked(true)
            sortMenu?.setIcon(R.drawable.ic_sort_inverted_time_white)
            saveSortMode(SortMode.LAST_USED)
            if (adapter != null) {
                adapter!!.setSortMode(SortMode.LAST_USED)
            }
            if (!settings!!.getUsedTokensDialogShown())
                showUsedTokensDialog()
        } else if (id == R.id.menu_sort_most_used) {
            item.setChecked(true)
            sortMenu?.setIcon(R.drawable.ic_sort_inverted_time_white)
            saveSortMode(SortMode.MOST_USED)
            if (adapter != null) {
                adapter!!.setSortMode(SortMode.MOST_USED)
            }
            if (!settings!!.getUsedTokensDialogShown())
                showUsedTokensDialog()
        } else if (tagsToggle?.onOptionsItemSelected(item) == true) {
            return true
        }

        return super.onOptionsItemSelected(item)
    }

    /** Only platform operations stay here; grouping and rendering belong to shared Compose. */
    private fun openVaultToolsDialog() {
        if (VaultSession.getKey() == null || isFinishing()) return
        val generation = VaultSession.generation()
        toolsPrompt?.dismiss()
        var host: VaultToolsComposeView? = null
        val closeHost = {
            val h = host
            if (toolsPrompt === h) toolsPrompt = null
            h?.dismiss()
            Unit
        }
        val actions = VaultActions(
            onImportUri = { openUriImportDialog() },
            onImportPasswords = { choosePasswordImport() },
            onImportEmail = { chooseEmailImport() },
            onImportThunderbird = { chooseThunderbirdImport() },
            onImportLinScp = { chooseLinScpImport() },
            onExportEncrypted = { launchBackupTool(Constants.INTENT_BACKUP_SAVE_DOCUMENT_CRYPT) },
            onRestoreEncrypted = { launchBackupTool(Constants.INTENT_BACKUP_OPEN_DOCUMENT_CRYPT) },
            onExportPreferences = { launchPreferencesTool(Constants.INTENT_SETTINGS_PREFERENCES_EXPORT) },
            onImportPreferences = { launchPreferencesTool(Constants.INTENT_SETTINGS_PREFERENCES_IMPORT) },
            onExportArchives = { openArchiveExportDialog() },
            onExportPasswords = { requestPasswordCsvExport(null) },
            onExportEmail = { chooseEmailExport() },
            onExportThunderbird = { chooseThunderbirdExport() },
            onExportLinScp = { chooseLinScpExport() },
            onStorageLocation = { openStorageLocationDialog() },
            onConfigureLayout = { openCardDisplayDialog() },
            onConfigureSearchFields = { openSearchFieldsDialog() },
            onConfigureAutoLock = if (settings!!.getAuthMethod() != AuthMethod.NONE) {
                { openAutoLockDialog() }
            } else null,
            onChangePassword = { openPasswordChangeDialog() },
            onToggleBackupTimestamp = {
                val saved = AppPreferences.getDefaultSharedPreferences(this).edit()
                    .putBoolean(getString(R.string.settings_key_backup_append_date_time),
                        !settings!!.getIsAppendingDateTimeToBackups()).commit()
                if (!saved) showVaultFeedback(R.string.backup_timestamp_save_failed)
            },
            onOpenAbout = { startActivity(Intent(this, AboutActivity::class.java)) },
            onOpenSettings = { startActivityForResult(Intent(this, SettingsActivity::class.java), Constants.INTENT_MAIN_SETTINGS) },
            onHardwareOath = { startActivity(Intent(this, HardwareKeyActivity::class.java)) }
        ).guarded {
            VaultSession.isCurrent(generation) && VaultSession.getKey() != null && !isFinishing()
        }
        host = VaultToolsComposeView(
            this,
            actions,
            AndroidVaultStrings.of(this).copy(
                backupTimestamp = AndroidVaultStrings.backupTimestamp(
                    this, settings!!.getIsAppendingDateTimeToBackups()
                )
            ),
            closeHost
        )
        toolsPrompt = host
        host.show()
    }

    private fun launchBackupTool(action: Int) {
        if (VaultSession.getKey() == null || isFinishing()) return
        startActivityForResult(Intent(this, BackupActivity::class.java)
            .putExtra(Constants.EXTRA_VAULT_TOOL_ACTION, action)
            .putExtra(Constants.EXTRA_VAULT_TOOL_GENERATION, VaultSession.generation().toString()),
            Constants.INTENT_MAIN_BACKUP)
    }

    private fun launchPreferencesTool(action: Int) {
        if (VaultSession.getKey() == null || isFinishing()) return
        startActivityForResult(Intent(this, SettingsActivity::class.java)
            .putExtra(Constants.EXTRA_VAULT_TOOL_ACTION, action)
            .putExtra(Constants.EXTRA_VAULT_TOOL_GENERATION, VaultSession.generation().toString()),
            Constants.INTENT_MAIN_SETTINGS)
    }

    private fun openStorageLocationDialog() {
        if (VaultSession.getKey() == null || isFinishing()) return
        storagePrompt?.dismiss()
        var host: StorageLocationComposeView? = null
        val closeHost = {
            val h = host
            if (storagePrompt === h) storagePrompt = null
            h?.dismiss()
            Unit
        }
        host = StorageLocationComposeView(
            activity = this,
            directory = getFilesDir().absolutePath,
            filenames = listOf(Constants.FILENAME_ENCRYPTED_KEY, Constants.FILENAME_DATABASE,
                Constants.FILENAME_DATABASE_BACKUP),
            title = getString(R.string.settings_title_storage_location),
            onDismiss = closeHost,
            strings = AndroidStorageLocationStrings.of(this)
        )
        storagePrompt = host
        host.show()
    }

    /** Independent of browser CSV availability: mixed revealed selections can export archives. */
    private fun openArchiveExportDialog() {
        val current = adapter ?: return
        val generation = VaultSession.generation()
        if (VaultSession.getKey() == null || isFinishing()) return
        val archives = current.getEntries().filter { it.isPasswordArchive() && current.isEntryRevealed(it) }
        if (archives.isEmpty()) {
            showVaultFeedback(R.string.password_export_failed, generation)
            return
        }
        passwordExportPrompt?.dismiss()
        var host: ArchiveExportComposeView? = null
        val closeHost = {
            val h = host
            if (passwordExportPrompt === h) passwordExportPrompt = null
            h?.dismiss()
            Unit
        }
        host = ArchiveExportComposeView(this,
            labels = archives.map { it.getLabel().ifBlank { "passwords.bin" } },
            strings = AndroidArchiveExportStrings.of(this),
            onSelect = { index ->
                closeHost()
                if (VaultSession.isCurrent(generation) && VaultSession.getKey() != null && !isFinishing()) {
                    archives.getOrNull(index)?.let { archive ->
                        if (current.isEntryRevealed(archive)) requestPasswordArchiveExport(archive)
                    }
                }
            }, onDismiss = closeHost)
        passwordExportPrompt = host
        host.show()
    }

    private fun openCardDisplayDialog(failed: Boolean = false) {
        if (VaultSession.getKey() == null || isFinishing()) return
        val generation = VaultSession.generation()
        cardDisplayPrompt?.dismiss()
        var host: CardDisplayComposeView? = null
        val closeHost = {
            val h = host
            if (cardDisplayPrompt === h) cardDisplayPrompt = null
            h?.dismiss()
            Unit
        }
        host = CardDisplayComposeView(
            activity = this,
            current = settings!!.currentCardDisplaySelection(this),
            failed = failed,
            onSave = { selection ->
                if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null || isFinishing()) {
                    closeHost()
                } else if (!settings!!.applyCardDisplaySelection(this, selection)) {
                    closeHost()
                    openCardDisplayDialog(failed = true)
                } else {
                    recreateActivity = false
                    closeHost()
                    hideProgressBar()
                    if (settings!!.isHideGlobalTimeoutEnabled()) {
                        timeoutAnimator?.cancel()
                    } else {
                        renderTokenTick()
                    }
                    adapter?.notifyDataSetChanged()
                }
            },
            onDismiss = closeHost
        )
        cardDisplayPrompt = host
        host.show()
    }

    private fun openSearchFieldsDialog() {
        if (VaultSession.getKey() == null || isFinishing()) return
        val generation = VaultSession.generation()
        searchFieldsPrompt?.dismiss()
        val options = Constants.SearchIncludes.values().toList()
        val arrayLabels = resources.getStringArray(R.array.settings_entries_search_includes)
        val labels = if (arrayLabels.size >= options.size) {
            options.indices.map { arrayLabels[it] }
        } else {
            listOf(
                getString(R.string.label_label),
                getString(R.string.label_issuer),
                getString(R.string.label_tags)
            )
        }
        val active = settings!!.getSearchValues().toSet()
        val initialSelected = options.indices.filter { options[it] in active }.toSet()
            .ifEmpty { setOf(0) }
        var host: MultiChoiceSelectionComposeView? = null
        val closeHost = {
            val h = host
            if (searchFieldsPrompt === h) searchFieldsPrompt = null
            h?.dismiss()
            Unit
        }
        host = MultiChoiceSelectionComposeView(
            activity = this,
            title = getString(R.string.menu_main_search_fields),
            message = getString(R.string.settings_desc_search_includes),
            items = labels,
            confirmLabel = getString(android.R.string.ok),
            dismissLabel = getString(android.R.string.cancel),
            initialSelected = initialSelected,
            onConfirm = { indices ->
                if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null || isFinishing()) {
                    closeHost()
                } else {
                    val chosen = indices.sorted().mapNotNull { options.getOrNull(it) }
                    if (chosen.isNotEmpty() && settings!!.setSearchValues(this, chosen)) {
                        closeHost()
                        adapter?.clearFilter()
                        setFilterString(filterString ?: "")
                    }
                }
            },
            onDismiss = closeHost,
            strings = AndroidSharedProgressStrings.of(this)
        )
        searchFieldsPrompt = host
        host.show()
    }

    private fun openAutoLockDialog(failed: Boolean = false) {
        if (VaultSession.getKey() == null || isFinishing()) return
        if (settings!!.getAuthMethod() == AuthMethod.NONE) return
        val generation = VaultSession.generation()
        autoLockPrompt?.dismiss()
        var host: AutoLockComposeView? = null
        val closeHost = {
            val h = host
            if (autoLockPrompt === h) autoLockPrompt = null
            h?.dismiss()
            Unit
        }
        host = AutoLockComposeView(
            activity = this,
            currentSeconds = settings!!.currentAutoLockSeconds(),
            relockOnBackground = settings!!.getRelockOnBackground(),
            failed = failed,
            strings = AndroidAutoLockStrings.of(this),
            onSave = { seconds, relockOnBackground ->
                if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null || isFinishing()) {
                    closeHost()
                } else if (!settings!!.applyAutoLockSettings(this, seconds, relockOnBackground)) {
                    closeHost()
                    openAutoLockDialog(failed = true)
                } else {
                    closeHost()
                    restartInactivityTimer()
                }
            },
            onDismiss = closeHost
        )
        autoLockPrompt = host
        host.show()
    }

    private fun cancelActivePasswordChangeTask() {
        val running = activePasswordChangeTask
        activePasswordChangeTask = null
        if (running != null) {
            running.setOutcomeCallback(null)
            running.cancel()
        }
    }

    private fun openPasswordChangeDialog() {
        val currentSettings = settings ?: return
        if (VaultSession.getKey() == null || isFinishing()) return
        if (currentSettings.getEncryption() != EncryptionType.PASSWORD ||
            currentSettings.getAuthMethod() != AuthMethod.PASSWORD) return
        if ((passwordChangePrompt as? PasswordChangeComposeView)?.busy == true) return
        cancelActivePasswordChangeTask()
        passwordChangePrompt?.dismiss()
        var host: PasswordChangeComposeView? = null
        val closeHost = {
            val h = host
            if (h?.busy != true) {
                cancelActivePasswordChangeTask()
                if (passwordChangePrompt === h) passwordChangePrompt = null
                h?.dismiss()
            }
            Unit
        }
        host = PasswordChangeComposeView(
            activity = this,
            maxFieldChars = InputPolicy.MAX_TEXT_CHARS,
            requiresUnlock = false,
            strings = AndroidPasswordChangeStrings.of(this),
            onSubmit = { current, next, confirmation ->
                val dialog = host
                val activeKey = VaultSession.getKey()
                val generation = VaultSession.generation()
                if (dialog == null || passwordChangePrompt !== dialog || activeKey == null || isFinishing() ||
                    currentSettings.getEncryption() != EncryptionType.PASSWORD ||
                    currentSettings.getAuthMethod() != AuthMethod.PASSWORD) {
                    closeHost()
                } else if (current.isEmpty() || next.isEmpty() || next == current || next != confirmation ||
                    current.length > InputPolicy.MAX_TEXT_CHARS || next.length > InputPolicy.MAX_TEXT_CHARS) {
                    dialog.updateState(busy = false, invalid = true, errorText = null, resetFields = true)
                } else {
                    var existingAuth = currentSettings.getAuthCredentials()
                    var isUpgrade = false
                    if (existingAuth.isEmpty()) {
                        existingAuth = currentSettings.getOldCredentials(AuthMethod.PASSWORD)
                        isUpgrade = true
                    }
                    if (existingAuth.isEmpty()) {
                        dialog.updateState(
                            busy = false,
                            invalid = false,
                            errorText = getString(R.string.auth_toast_password_missing),
                            resetFields = true
                        )
                    } else {
                        dialog.updateState(busy = true, invalid = false, errorText = null, result = null)
                        cancelActivePasswordChangeTask()
                        val verifyTask = AuthenticationTask(this, isUpgrade, existingAuth, current)
                        activePasswordChangeTask = verifyTask
                        verifyTask.setOutcomeCallback { verifyOutcome ->
                            if (activePasswordChangeTask !== verifyTask) {
                                verifyTask.disposeOutcome(verifyOutcome)
                                return@setOutcomeCallback
                            }
                            activePasswordChangeTask = null
                            if (verifyOutcome !is TaskOutcome.Value) {
                                verifyTask.disposeOutcome(verifyOutcome)
                                if (passwordChangePrompt === dialog && !isFinishing()) {
                                    dialog.updateState(
                                        busy = false,
                                        invalid = false,
                                        errorText = getString(R.string.settings_toast_encryption_change_failed),
                                        resetFields = true
                                    )
                                }
                                return@setOutcomeCallback
                            }
                            val authResult = verifyOutcome.value
                            if (authResult !is AuthenticationOutcome.Verified) {
                                if (passwordChangePrompt === dialog && !isFinishing()) {
                                    dialog.updateState(
                                        busy = false,
                                        invalid = false,
                                        errorText = getString(R.string.settings_toast_biometric_wrong_password),
                                        resetFields = true
                                    )
                                }
                                return@setOutcomeCallback
                            }
                            try {
                                if (passwordChangePrompt !== dialog || isFinishing() ||
                                    !VaultSession.isCurrent(generation) || VaultSession.getKey() !== activeKey) {
                                    closeHost()
                                    return@setOutcomeCallback
                                }
                                val rekeyTask = ChangeCredentialsTask(
                                    this,
                                    EncryptionType.PASSWORD,
                                    activeKey,
                                    AuthMethod.PASSWORD,
                                    next
                                )
                                activePasswordChangeTask = rekeyTask
                                rekeyTask.setOutcomeCallback { rekeyOutcome ->
                                    if (activePasswordChangeTask !== rekeyTask) {
                                        rekeyTask.disposeOutcome(rekeyOutcome)
                                        return@setOutcomeCallback
                                    }
                                    activePasswordChangeTask = null
                                    val changed = (rekeyOutcome as? TaskOutcome.Value)?.value
                                    val nextKey = changed?.newEncryptionKey
                                    if (changed != null && changed.success && nextKey != null) {
                                        val activated = synchronized(VaultSession.MutationLock) {
                                            if (VaultSession.isCurrent(generation) &&
                                                VaultSession.activate(nextKey, generation) is SessionCommandResult.Applied) {
                                                adapter?.encryptionKey = nextKey
                                                true
                                            } else {
                                                false
                                            }
                                        }
                                        if (activated) {
                                            publishComposeVault()
                                            if (passwordChangePrompt === dialog && !isFinishing()) {
                                                dialog.updateState(
                                                    busy = false,
                                                    invalid = false,
                                                    errorText = null,
                                                    result = getString(R.string.settings_toast_encryption_change_success)
                                                )
                                            }
                                        } else {
                                            VaultSession.lock()
                                        }
                                    } else {
                                        rekeyTask.disposeOutcome(rekeyOutcome)
                                        if (passwordChangePrompt === dialog && !isFinishing()) {
                                            dialog.updateState(
                                                busy = false,
                                                invalid = false,
                                                errorText = getString(R.string.settings_toast_encryption_change_failed),
                                                resetFields = true
                                            )
                                        }
                                    }
                                }
                                rekeyTask.execute()
                            } finally {
                                authResult.close()
                            }
                        }
                        verifyTask.execute()
                    }
                }
            },
            onDismiss = closeHost
        )
        passwordChangePrompt = host
        host.show()
    }

    private fun showUsedTokensDialog() {
        usedTokensPrompt?.dismiss()
        var host: EntryDetailsComposeView? = null
        val closeHost = {
            val h = host
            if (usedTokensPrompt === h) usedTokensPrompt = null
            h?.dismiss()
            settings!!.setUsedTokensDialogShown(true)
        }
        host = EntryDetailsComposeView(
            activity = this,
            title = getString(R.string.dialog_title_used_tokens),
            body = getString(R.string.dialog_msg_used_tokens),
            confirmLabel = getString(android.R.string.ok),
            onDismiss = closeHost
        )
        usedTokensPrompt = host
        host.show()
    }

    private fun setupDrawer() {
        val drawerList = requireNotNull(findViewById<ListView>(R.id.tags_list_in_drawer))
        tagsDrawerListView = drawerList
        val drawerLayout = requireNotNull(findViewById<DrawerLayout>(R.id.drawer_layout))
        tagsDrawerLayout = drawerLayout

        val toggle = object : ActionBarDrawerToggle(this, drawerLayout, R.string.drawer_open, R.string.drawer_close) {
            override fun onDrawerOpened(drawerView: View) {
                super.onDrawerOpened(drawerView)

                getSupportActionBar()?.setTitle(R.string.label_tags)

                invalidateOptionsMenu()
            }

            override fun onDrawerClosed(view: View) {
                super.onDrawerClosed(view)

                getSupportActionBar()?.setTitle(R.string.app_name)

                invalidateOptionsMenu()
            }
        }
        tagsToggle = toggle

        toggle.setDrawerIndicatorEnabled(true)
        drawerLayout.addDrawerListener(toggle)

        val noTagsButton = requireNotNull(findViewById<CheckedTextView>(R.id.no_tags_entries))
        val allTagsButton = requireNotNull(findViewById<CheckedTextView>(R.id.all_tags_in_drawer))
        val drawerAdapter = requireNotNull(tagsDrawerAdapter)

        allTagsButton.setOnClickListener { view ->
            val checkedTextView = view as CheckedTextView
            checkedTextView.isChecked = !checkedTextView.isChecked

            settings!!.setAllTagsToggle(checkedTextView.isChecked)

            for (i in 0 until drawerList.childCount) {
                val childCheckBox = drawerList.getChildAt(i) as CheckedTextView
                childCheckBox.isChecked = checkedTextView.isChecked
            }

            for (tag in drawerAdapter.getTags()) {
                drawerAdapter.setTagState(tag, checkedTextView.isChecked)
                settings!!.setTagToggle(tag, checkedTextView.isChecked)
            }

            if (checkedTextView.isChecked &&
                    settings!!.getTagFunctionality() == Constants.TagFunctionality.SINGLE &&
                    !noTagsButton.isChecked) {
                noTagsButton.isChecked = true
                settings!!.setNoTagsToggle(true)
            }

            if (checkedTextView.isChecked) {
                adapter?.filterByTags(drawerAdapter.getActiveTags())
            } else {
                adapter?.filterByTags(ArrayList())
            }
        }
        allTagsButton.isChecked = settings!!.getAllTagsToggle()

        noTagsButton.setOnClickListener { view ->
            val checkedTextView = view as CheckedTextView
            checkedTextView.isChecked = !checkedTextView.isChecked

            if (settings!!.getTagFunctionality() == Constants.TagFunctionality.SINGLE) {
                checkedTextView.isChecked = true
                allTagsButton.isChecked = false
                settings!!.setAllTagsToggle(false)

                for (tag in drawerAdapter.getTags()) {
                    settings!!.setTagToggle(tag, false)
                    drawerAdapter.setTagState(tag, false)
                }
            }

            settings!!.setNoTagsToggle(checkedTextView.isChecked)
            adapter?.filterByTags(drawerAdapter.getActiveTags())
        }
        noTagsButton.isChecked = settings!!.getNoTagsToggle()

        drawerList.adapter = drawerAdapter
        drawerList.onItemClickListener = AdapterView.OnItemClickListener { _, view, position, _ ->
            val checkedTextView = view as CheckedTextView
            // The row text carries the entry count (#994, "tag (3)"), so the clicked tag is
            // resolved by position; parsing the text stored a toggle for a tag that does not exist
            // and left the filter unchanged.
            val tag = drawerAdapter.getItem(position) ?: return@OnItemClickListener

            if (settings!!.getTagFunctionality() == Constants.TagFunctionality.SINGLE) {
                allTagsButton.isChecked = false
                settings!!.setAllTagsToggle(false)
                noTagsButton.isChecked = false
                settings!!.setNoTagsToggle(false)

                for (tag in drawerAdapter.getTags()) {
                    settings!!.setTagToggle(tag, false)
                    drawerAdapter.setTagState(tag, false)
                }
                checkedTextView.isChecked = true
            } else {
                checkedTextView.isChecked = !checkedTextView.isChecked
            }

            settings!!.setTagToggle(tag, checkedTextView.isChecked)
            drawerAdapter.setTagState(tag, checkedTextView.isChecked)

            if (!checkedTextView.isChecked) {
                allTagsButton.isChecked = false
                settings!!.setAllTagsToggle(false)
            }

            if (settings!!.getTagFunctionality() != Constants.TagFunctionality.SINGLE &&
                    drawerAdapter.allTagsActive()) {
                allTagsButton.isChecked = true
                settings!!.setAllTagsToggle(true)
            }

            adapter?.filterByTags(drawerAdapter.getActiveTags())
        }

        adapter?.filterByTags(drawerAdapter.getActiveTags())
    }

    /** Rebuilds the tag drawer after entries were added or removed. */
    fun refreshTags() {
        val drawerAdapter = tagsDrawerAdapter ?: return
        val tagsHashMap = HashMap<String, Boolean?>()
        for (tag in drawerAdapter.getTags()) {
            tagsHashMap[tag] = false
        }
        for (tag in drawerAdapter.getActiveTags()) {
            tagsHashMap[tag] = true
        }
        val activateNewTags = settings!!.getAllTagsToggle() ||
            settings!!.getTagFunctionality() != Constants.TagFunctionality.SINGLE
        for (tag in adapter?.getTags() ?: ArrayList()) {
            if (!tagsHashMap.containsKey(tag))
                tagsHashMap[tag] = activateNewTags
        }
        drawerAdapter.setTags(tagsHashMap)
        // Recompute the counts: a restored/imported entry set changes them, and a tag that is new
        // to the drawer has no count yet (#994).
        adapter?.let { drawerAdapter.setTagCounts(it.getTagCounts()) }
        adapter?.filterByTags(drawerAdapter.getActiveTags())
    }

    public override fun onUserInteraction() {
        super.onUserInteraction()
        restartInactivityTimer()
    }

    /** The screen translates preferences to policy; the timer owns only scheduling. */
    private fun restartInactivityTimer() {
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
    private fun inactivityRelockExpired(): Boolean {
        val timers = screenTimers ?: return false
        return relockInactivityDelayMillis() > 0L && timers.hasInactivityExpired()
    }

    /** Rendering stays in the Activity; scheduling and teardown do not. */
    private fun renderTokenTick() {
        if (!settings!!.isHideGlobalTimeoutEnabled()) {
            val progress = (TokenCalculator.TOTP_DEFAULT_PERIOD -
                    (System.currentTimeMillis() / 1000) % TokenCalculator.TOTP_DEFAULT_PERIOD).toInt()
            val bar = progressBar
            if (bar != null) {
                bar.progress = progress * 100
                timeoutAnimator?.cancel()
                val animation = ObjectAnimator.ofInt(bar, "progress", (progress - 1) * 100)
                animation.setDuration(animatorDuration)
                animation.setInterpolator(LinearInterpolator())
                timeoutAnimator = animation
                animation.start()
            }
        }
        adapter?.updateTimeBasedTokens()
        publishComposeVault()
    }

    private fun showSharedCreation(type: Entry.OTPType = Entry.OTPType.TOTP) {
        publishComposeVault()
        adapter?.openSharedCreation(type)
    }

    /** Publish one shared frame. The existing Activity owns search/tabs/drawer and the tick. */
    private fun publishComposeVault() {
        val container = findViewById<FrameLayout>(R.id.cardList) ?: return
        val controller = adapter ?: return
        // Every field the shared screen shows, from the resources that carry the translations; this
        // used to hand-copy sixteen of them and leave the rest English.
        val strings = AndroidVaultStrings.of(this)
        val published = controller.composeFrame(System.currentTimeMillis(), strings)
        if (published == null) {
            composeVaultView?.clear()
            composeVaultView = null
            composeVaultGeneration = -1L
            container.removeAllViews()
            return
        }
        val appearance = controller.composeAppearance()
        val generation = VaultSession.generation()
        var view = composeVaultView
        if (view == null || composeVaultGeneration != generation || composeVaultAppearance != appearance) {
            view?.clear()
            container.removeAllViews()
            view = VaultComposeView(
                this, strings, VaultActions(), appearance, AndroidIssuerArtwork(this)::load,
                emailStrings = AndroidEmailDialogStrings.of(this),
                linScpStrings = AndroidLinScpExportStrings.of(this),
                linScpImportStrings = AndroidLinScpImportStrings.of(this),
                emailAccountStrings = AndroidSharedEmailAccountStrings.of(this),
                pickerStrings = AndroidSharedThumbnailPickerStrings.of(this)
            )
            composeVaultView = view
            composeVaultGeneration = generation
            composeVaultAppearance = appearance
            container.addView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        deliverBackupFeedback()
        view.onOpenUriImport = { openUriImportDialog() }
        controller.attachComposeEditor(view)
        view.render(published.state, VaultActions(
            onImportUri = { openUriImportDialog() },
            onImportPasswords = { choosePasswordImport() },
            onImportEmail = { chooseEmailImport() },
            onImportThunderbird = { chooseThunderbirdImport() },
            onImportLinScp = { chooseLinScpImport() },
            onExportEncrypted = { launchBackupTool(Constants.INTENT_BACKUP_SAVE_DOCUMENT_CRYPT) },
            onRestoreEncrypted = { launchBackupTool(Constants.INTENT_BACKUP_OPEN_DOCUMENT_CRYPT) },
            onExportPreferences = { launchPreferencesTool(Constants.INTENT_SETTINGS_PREFERENCES_EXPORT) },
            onImportPreferences = { launchPreferencesTool(Constants.INTENT_SETTINGS_PREFERENCES_IMPORT) },
            onExportArchives = { openArchiveExportDialog() },
            onExportPasswords = { requestPasswordCsvExport(null) },
            onExportEmail = { chooseEmailExport() },
            onExportThunderbird = { chooseThunderbirdExport() },
            onExportLinScp = { chooseLinScpExport() },
            onStorageLocation = { openStorageLocationDialog() },
            onConfigureLayout = { openCardDisplayDialog() },
            onConfigureSearchFields = { openSearchFieldsDialog() },
            onConfigureAutoLock = if (settings!!.getAuthMethod() != AuthMethod.NONE) {
                { openAutoLockDialog() }
            } else null,
            onChangePassword = { openPasswordChangeDialog() },
            onToggleBackupTimestamp = {
                val saved = AppPreferences.getDefaultSharedPreferences(this).edit()
                    .putBoolean(getString(R.string.settings_key_backup_append_date_time),
                        !settings!!.getIsAppendingDateTimeToBackups()).commit()
                if (!saved) showVaultFeedback(R.string.backup_timestamp_save_failed)
            },
            onOpenAbout = { startActivity(Intent(this, AboutActivity::class.java)) },
            onOpenSettings = { startActivityForResult(Intent(this, SettingsActivity::class.java), Constants.INTENT_MAIN_SETTINGS) },
            onHardwareOath = { startActivity(Intent(this, HardwareKeyActivity::class.java)) },
            onLock = { authenticate(R.string.auth_msg_authenticate) },
            onQueryChange = { setFilterString(it) },
            onSelectCategory = { category ->
                findViewById<TabLayout>(R.id.entry_categories)?.getTabAt(category.ordinal)?.select()
                controller.setCategory(category)
            },
            onSelectSort = {
                saveSortMode(it); controller.setSortMode(it)
                if ((it == SortMode.LAST_USED || it == SortMode.MOST_USED) && !settings!!.getUsedTokensDialogShown()) showUsedTokensDialog()
            },
            onToggleTag = { tag -> toggleSharedTag(tag) },
            onToggleUntagged = { toggleSharedTag(null) },
            onCycleTagRule = {
                val rules = Constants.TagFunctionality.values()
                settings!!.applyTagBehavior(this, rules[(settings!!.getTagFunctionality().ordinal + 1) % rules.size])
                controller.filterByTags(tagsDrawerAdapter?.getActiveTags().orEmpty())
            },
            onClearFilters = { clearSharedFilters() },
            onAddEntry = { controller.openCreationForCategory() },
            onCopyToken = { published.perform(it.id, AndroidCardCommand.COPY) },
            onCopyAccount = { published.perform(it.id, AndroidCardCommand.COPY_ACCOUNT) },
            onCopyPassword = { published.perform(it.id, AndroidCardCommand.COPY_PASSWORD) },
            onViewEmailDetails = { published.perform(it.id, AndroidCardCommand.EMAIL_DETAILS) },
            onEditEntry = { published.perform(it.id, AndroidCardCommand.EDIT) },
            onDelete = { published.perform(it.id, AndroidCardCommand.DELETE) },
            onToggleReveal = { published.perform(it.id, AndroidCardCommand.TOGGLE_REVEAL) },
            onCardTap = { published.perform(it.id, AndroidCardCommand.SINGLE_TAP) },
            onCardDoubleTap = { published.perform(it.id, AndroidCardCommand.DOUBLE_TAP) },
            onNextCounter = { published.perform(it.id, AndroidCardCommand.NEXT_COUNTER) },
            onEditCounter = { published.perform(it.id, AndroidCardCommand.EDIT_COUNTER) },
            onEnterPin = { published.perform(it.id, AndroidCardCommand.ENTER_PIN) },
            onMoveUp = { published.perform(it.id, AndroidCardCommand.MOVE_UP) },
            onMoveDown = { published.perform(it.id, AndroidCardCommand.MOVE_DOWN) }
        ).guarded { VaultSession.isCurrent(generation) && VaultSession.getKey() != null && controller === adapter && !isFinishing() })
    }

    /** Tag semantics match the former drawer; the shared chips own all visible controls. */
    private fun toggleSharedTag(tag: String?) {
        val tags = tagsDrawerAdapter ?: return
        if (tag != null && tag !in tags.getTags()) return
        val single = settings!!.getTagFunctionality() == Constants.TagFunctionality.SINGLE
        val selected = if (tag == null) settings!!.getNoTagsToggle() else tags.getActiveTags().contains(tag)
        if (single) {
            tags.getTags().forEach { settings!!.setTagToggle(it, false); tags.setTagState(it, false) }
            settings!!.setNoTagsToggle(false)
        }
        settings!!.setAllTagsToggle(false)
        if (tag == null) settings!!.setNoTagsToggle(single || !selected)
        else { settings!!.setTagToggle(tag, single || !selected); tags.setTagState(tag, single || !selected) }
        adapter?.filterByTags(tags.getActiveTags())
    }

    private fun clearSharedFilters() {
        val tags = tagsDrawerAdapter ?: return
        settings!!.setAllTagsToggle(true)
        settings!!.setNoTagsToggle(true)
        tags.getTags().forEach { settings!!.setTagToggle(it, true); tags.setTagState(it, true) }
        setFilterString("")
        adapter?.filterByTags(tags.getActiveTags())
    }

    fun showEntryCategory(entry: Entry) {
        // One mapping for both clients: the tab strip and the projection are built from the same
        // category list, so a new entry kind lands in its tab without a second lookup table.
        val category = EntryListPresentation.categoryOf(entry)
        findViewById<TabLayout>(R.id.entry_categories)?.getTabAt(category.ordinal)?.select()
    }

    private fun chooseEmailImport() {
        if (VaultSession.getKey() == null) return
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
        try { startActivityForResult(intent, Constants.INTENT_MAIN_EMAIL_IMPORT) }
        catch (_: Exception) { showVaultFeedback(R.string.email_import_failed) }
    }

    private fun chooseEmailExport() {
        val emailEntries = adapter?.getEntries()?.filter { it.isEmail() } ?: emptyList()
        if (emailEntries.isEmpty()) {
            showVaultFeedback(R.string.email_export_empty)
            return
        }
        val selectionGeneration = VaultSession.generation()
        val labels = emailEntries.map { "${it.getLabel()} (${it.getIssuer()})" }
        emailExportSelectionDialog?.dismiss()
        var host: MultiChoiceSelectionComposeView? = null
        val closeHost = {
            val h = host
            if (emailExportSelectionDialog === h) emailExportSelectionDialog = null
            h?.dismiss()
            Unit
        }
        host = MultiChoiceSelectionComposeView(
            activity = this,
            title = getString(R.string.email_export_select),
            message = getString(R.string.email_export_warning),
            items = labels,
            confirmLabel = getString(R.string.email_export),
            dismissLabel = getString(android.R.string.cancel),
            onConfirm = { selectedIndices ->
                val owned = emailExportSelectionDialog === host && host?.dismissals == 0
                closeHost()
                if (!owned) return@MultiChoiceSelectionComposeView
                if (!VaultSession.isCurrent(selectionGeneration) || VaultSession.getKey() == null) return@MultiChoiceSelectionComposeView
                val chosen = emailEntries.filterIndexed { index, _ -> index in selectedIndices }
                if (chosen.isEmpty()) return@MultiChoiceSelectionComposeView
                val accounts = try { chosen.map { it.getEmailAccount() } }
                    catch (_: Exception) { showVaultFeedback(R.string.email_export_failed, selectionGeneration); return@MultiChoiceSelectionComposeView }
                val file = try { EmailMaterial.exportBackup(accounts) }
                    catch (_: Exception) { showVaultFeedback(R.string.email_export_failed, selectionGeneration); return@MultiChoiceSelectionComposeView }
                val uriIntent = Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/json").putExtra(Intent.EXTRA_TITLE, "fairemail-accounts.json")
                try {
                    emailExportPending = file
                    emailExportGeneration = VaultSession.generation()
                    startActivityForResult(uriIntent, Constants.INTENT_MAIN_EMAIL_EXPORT)
                } catch (_: Exception) {
                    file.fill(0); emailExportPending = null; emailExportGeneration = -1L
                    showVaultFeedback(R.string.email_export_failed, selectionGeneration)
                }
            },
            onDismiss = closeHost,
            strings = AndroidSharedProgressStrings.of(this)
        )
        emailExportSelectionDialog = host
        host.show()
    }

    private var emailExportPending: ByteArray? = null
    private var emailExportGeneration: Long = -1L
    private var emailImportPendingUri: Uri? = null
    private var emailImportPrompt: ComposeDialogHost? = null
    private var passwordImportPrompt: ComposeDialogHost? = null
    private var autoTimePrompt: ComposeDialogHost? = null
    private var emailImportBytes: ByteArray? = null
    private var emailExportSelectionDialog: ComposeDialogHost? = null

    private fun resumeEmailImport() {
        val uri = emailImportPendingUri ?: return
        val current = adapter ?: return
        if (authenticationPending || introPending || VaultSession.getKey() == null ||
            current.encryptionKey !== VaultSession.getKey() || inactivityRelockExpired()) return
        emailImportPendingUri = null
        importEmailDocument(uri)
    }

    private fun importEmailDocument(uri: Uri) {
        val generation = VaultSession.generation()
        val current = adapter ?: return
        if (VaultSession.getKey() == null || current.encryptionKey !== VaultSession.getKey()) return
        val bytes = try {
            getContentResolver().openInputStream(uri).use { BoundedInputReader.read(it, 8 * 1024 * 1024) }
        } catch (_: Exception) {
            showVaultFeedback(R.string.email_import_failed, generation)
            return
        }
        try {
            importEmailBytes(bytes, null, generation)
            bytes.fill(0)
        } catch (_: Exception) {
            // FairEmail's normal export can be password encrypted. Prompt only when a plain/gzip
            // import did not parse; the shared Compose form never retains view state across lock.
            emailImportPrompt?.dismiss()
            emailImportPrompt = null
            emailImportBytes?.fill(0)
            emailImportBytes = bytes
            val pending = object { var host: ComposeDialogHost? = null }
            val cleanup = {
                bytes.fill(0)
                if (emailImportBytes === bytes) emailImportBytes = null
                pending.host?.dismiss()
                if (emailImportPrompt === pending.host) emailImportPrompt = null
            }
            val view = EmailImportPasswordComposeView(
                activity = this,
                onRead = { password ->
                    if (emailImportPrompt !== pending.host || emailImportBytes !== bytes ||
                        adapter !== current || !VaultSession.isCurrent(generation) ||
                        VaultSession.getKey() == null || current.encryptionKey !== VaultSession.getKey()) false
                    else try {
                        importEmailBytes(bytes, password, generation)
                        cleanup()
                        true
                    } catch (_: Exception) {
                        false // The shared password form renders the retry failure.
                    }
                },
                onDismiss = cleanup,
                strings = AndroidEmailImportStrings.of(this)
            ).apply {
                isSaveEnabled = false
            }
            pending.host = view
            emailImportPrompt = view
            view.show()
        }
    }

    private fun importEmailBytes(bytes: ByteArray, password: String?, generation: Long) {
        if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null ||
            adapter?.encryptionKey !== VaultSession.getKey()) throw IllegalStateException("Session changed")
        val incoming = ArrayList<Entry>()
        try {
            for (account in EmailMaterial.importBackup(bytes, password))
                incoming.add(Entry.email(account.account, account.identity, account.identities))
            val result = adapter?.importEntries(incoming)
            if (result == null) throw IllegalStateException("Vault unavailable")
            showVaultFeedback(R.string.email_import_success, generation)
            findViewById<TabLayout>(R.id.entry_categories)?.getTabAt(EntryListPresentation.Category.EMAILS.ordinal)?.select()
        } catch (error: Exception) {
            incoming.forEach { it.destroy() }
            throw error
        }
    }

    private fun saveEmailExport(uri: Uri) {
        val bytes = emailExportPending ?: return
        emailExportPending = null
        val generation = emailExportGeneration
        emailExportGeneration = -1L
        val authorized = VaultSession.isCurrent(generation) && VaultSession.getKey() != null
        val saved = authorized && try {
            StorageAccessHelper.saveFile(this, uri, bytes, java.util.function.BooleanSupplier {
                VaultSession.isCurrent(generation) && VaultSession.getKey() != null
            })
        } catch (_: Exception) { false }
        bytes.fill(0)
        if (!saved) StorageAccessHelper.deleteContentFile(this, uri)
        showVaultFeedback(if (saved) R.string.email_export_success else R.string.email_export_failed, generation)
    }

    private fun clearPasswordImportState() {
        passwordImportPending = false
        passwordImportBytes?.fill(0)
        passwordImportBytes = null
        passwordImportPreview?.forEach { it.destroy() }
        passwordImportPreview = null
        passwordImportPrompt?.dismiss()
        passwordImportPrompt = null
    }

    private fun clearThunderbirdImportState() {
        thunderbirdImportPreview?.forEach { it.destroy() }
        thunderbirdImportPreview = null
        thunderbirdImportPrompt?.dismiss()
        thunderbirdImportPrompt = null
    }

    private fun choosePasswordImport() {
        if (VaultSession.getKey() == null) return
        clearPasswordImportState()
        passwordExportName = null
        passwordExportDigest = null
        passwordImportPending = true
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
        try { startActivityForResult(intent, Constants.INTENT_MAIN_PASSWORD_IMPORT) }
        catch (_: Exception) {
            passwordImportPending = false
            showVaultFeedback(R.string.password_import_failed)
        }
    }

    /** Starts an explicit user-confirmed export of a revealed stored password archive. */
    fun requestPasswordArchiveExport(entry: Entry) {
        val current = adapter ?: return
        val generation = VaultSession.generation()
        if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) return
        val digest = current.passwordArchiveDigest(entry, generation)
        if (digest == null) {
            showVaultFeedback(R.string.password_export_failed, generation)
            return
        }
        val title = entry.getLabel().ifBlank { "passwords.bin" }
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/octet-stream")
            .putExtra(Intent.EXTRA_TITLE, title)
        try {
            passwordImportPending = false
            passwordExportName = entry.getLabel()
            passwordExportDigest = digest
            startActivityForResult(intent, Constants.INTENT_MAIN_PASSWORD_EXPORT)
        } catch (_: Exception) {
            passwordExportName = null
            passwordExportDigest = null
            showVaultFeedback(R.string.password_export_failed, generation)
        }
    }

    /** A picker may outlive a lock/recreation. Only resume after a fresh vault unlock. */
    private fun resumePasswordOperation() {
        val uri = passwordPendingUri ?: return
        val current = adapter ?: return
        if (authenticationPending || introPending || VaultSession.getKey() == null ||
            current.encryptionKey !== VaultSession.getKey() || inactivityRelockExpired()) return
        passwordPendingUri = null
        if (passwordImportPending) {
            passwordImportPending = false
            openPasswordImportDialog(uri)
            return
        }
        val name = passwordExportName
        val digest = passwordExportDigest
        passwordExportName = null
        passwordExportDigest = null
        val generation = VaultSession.generation()
        val entry = if (name != null && digest != null) current.findPasswordArchive(name, digest) else null
        val bytes = if (entry != null) current.passwordArchiveForExport(entry, generation) else null
        val saved = if (bytes == null) false else try {
            StorageAccessHelper.saveFile(this, uri, bytes, java.util.function.BooleanSupplier {
                !inactivityRelockExpired() && current.canExportPasswordArchive(entry!!, generation)
            })
        } finally { bytes.fill(0) }
        if (!saved) StorageAccessHelper.deleteContentFile(this, uri)
        showVaultFeedback(if (saved) R.string.password_export_success else R.string.password_export_failed, generation)
    }

    private fun openPasswordImportDialog(uri: Uri) {
        val generation = VaultSession.generation()
        if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) return
        val bytes = try {
            getContentResolver().openInputStream(uri).use {
                BoundedInputReader.read(it, BrowserPasswordCsv.MAX_FILE_BYTES)
            }
        } catch (_: Exception) {
            showVaultFeedback(R.string.password_import_failed, generation)
            return
        }
        val filename = StorageAccessHelper.getContentFileName(this, uri).ifBlank { "passwords.csv" }
        clearPasswordImportState()
        passwordImportBytes = bytes
        val pending = object { var host: ComposeDialogHost? = null }
        val cleanup = {
            bytes.fill(0)
            if (passwordImportBytes === bytes) passwordImportBytes = null
            passwordImportPreview?.forEach { it.destroy() }
            passwordImportPreview = null
            pending.host?.dismiss()
            if (passwordImportPrompt === pending.host) passwordImportPrompt = null
        }
        val view = PasswordImportComposeView(
            activity = this,
            onRead = { mode ->
                passwordImportPreview?.forEach { it.destroy() }
                passwordImportPreview = null
                if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) null
                else try {
                    val incoming = PasswordImport.prepare(bytes, filename, mode)
                    passwordImportPreview = incoming
                    incoming.size
                } catch (_: Exception) {
                    null
                }
            },
            onConfirm = {
                if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) {
                    cleanup()
                    false
                } else {
                    val incoming = passwordImportPreview
                    passwordImportPreview = null
                    if (incoming == null) {
                        false
                    } else try {
                        val outcome = adapter?.importEntries(ArrayList(incoming)) ?: run {
                            incoming.forEach { it.destroy() }
                            throw IllegalStateException()
                        }
                        cleanup()
                        showVaultFeedback(R.string.password_import_success, generation)
                        findViewById<TabLayout>(R.id.entry_categories)?.getTabAt(EntryListPresentation.Category.PASSWORDS.ordinal)?.select()
                        outcome != null
                    } catch (_: Exception) {
                        false // The shared import form renders the retry failure.
                    }
                }
            },
            onDismiss = cleanup,
            strings = AndroidSharedPasswordImportStrings.of(this)
        ).apply {
            isSaveEnabled = false
        }
        pending.host = view
        passwordImportPrompt = view
        view.show()
    }

    private fun chooseThunderbirdImport() {
        if (VaultSession.getKey() == null) return
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
        try { startActivityForResult(intent, Constants.INTENT_MAIN_THUNDERBIRD_IMPORT) }
        catch (_: Exception) { showVaultFeedback(R.string.thunderbird_import_failed) }
    }

    private fun resumeThunderbirdOperation() {
        val uri = thunderbirdPendingUri ?: return
        val current = adapter ?: return
        if (authenticationPending || introPending || VaultSession.getKey() == null ||
            current.encryptionKey !== VaultSession.getKey() || inactivityRelockExpired()) return
        thunderbirdPendingUri = null
        importThunderbirdDocument(uri)
    }

    private fun importThunderbirdDocument(uri: Uri) {
        val generation = VaultSession.generation()
        if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) return
        var bytes: ByteArray? = null
        val incoming: List<Entry>
        try {
            bytes = getContentResolver().openInputStream(uri).use { BoundedInputReader.read(it, ThunderbirdCsv.MAX_FILE_BYTES) }
            incoming = ThunderbirdImport.prepare(bytes)
        } catch (_: Exception) {
            showVaultFeedback(R.string.thunderbird_import_failed, generation)
            return
        } finally { bytes?.fill(0) }
        clearThunderbirdImportState()
        thunderbirdImportPreview = incoming
        val pending = object { var host: ComposeDialogHost? = null }
        val cleanup = {
            if (thunderbirdImportPreview === incoming) {
                incoming.forEach { it.destroy() }
                thunderbirdImportPreview = null
            }
            pending.host?.dismiss()
            if (thunderbirdImportPrompt === pending.host) thunderbirdImportPrompt = null
        }
        val view = DeleteConfirmationComposeView(
            activity = this,
            title = getString(R.string.thunderbird_import),
            message = "${incoming.size} email credentials ready. Import merges them into the current vault; identical entries are skipped.",
            confirmLabel = getString(android.R.string.ok),
            dismissLabel = getString(android.R.string.cancel),
            onConfirm = {
                if (thunderbirdImportPrompt !== pending.host || thunderbirdImportPreview !== incoming)
                    return@DeleteConfirmationComposeView
                thunderbirdImportPreview = null
                pending.host?.dismiss()
                if (thunderbirdImportPrompt === pending.host) thunderbirdImportPrompt = null
                if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) {
                    incoming.forEach { it.destroy() }
                    return@DeleteConfirmationComposeView
                }
                try {
                    adapter?.importEntries(ArrayList(incoming)) ?: run {
                        incoming.forEach { it.destroy() }
                        throw IllegalStateException()
                    }
                    showVaultFeedback(R.string.thunderbird_import_success, generation)
                    findViewById<TabLayout>(R.id.entry_categories)?.getTabAt(EntryListPresentation.Category.EMAILS.ordinal)?.select()
                } catch (_: Exception) {
                    showVaultFeedback(R.string.thunderbird_import_failed, generation)
                }
            },
            onDismiss = cleanup
        )
        pending.host = view
        thunderbirdImportPrompt = view
        view.show()
    }

    private fun chooseThunderbirdExport() {
        val entries = adapter?.getEntries()?.filter { ThunderbirdImport.isExportable(it) } ?: emptyList()
        if (entries.isEmpty()) {
            showVaultFeedback(R.string.thunderbird_export_empty)
            return
        }
        val selectionGeneration = VaultSession.generation()
        val labels = entries.map { "${it.getLabel()} (${it.getIssuer()})" }
        thunderbirdExportSelectionDialog?.dismiss()
        var host: MultiChoiceSelectionComposeView? = null
        val closeHost = {
            val h = host
            if (thunderbirdExportSelectionDialog === h) thunderbirdExportSelectionDialog = null
            h?.dismiss()
            Unit
        }
        host = MultiChoiceSelectionComposeView(
            activity = this,
            title = getString(R.string.thunderbird_export_select),
            message = getString(R.string.thunderbird_export_warning),
            items = labels,
            confirmLabel = getString(R.string.thunderbird_export),
            dismissLabel = getString(android.R.string.cancel),
            onConfirm = { selectedIndices ->
                val owned = thunderbirdExportSelectionDialog === host && host?.dismissals == 0
                closeHost()
                if (!owned) return@MultiChoiceSelectionComposeView
                if (!VaultSession.isCurrent(selectionGeneration) || VaultSession.getKey() == null) return@MultiChoiceSelectionComposeView
                val chosen = entries.filterIndexed { index, _ -> index in selectedIndices }
                if (chosen.isEmpty()) return@MultiChoiceSelectionComposeView
                val file = try { ThunderbirdImport.exportCsv(chosen) }
                    catch (_: Exception) { showVaultFeedback(R.string.thunderbird_export_failed, selectionGeneration); return@MultiChoiceSelectionComposeView }
                val uriIntent = Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("text/csv").putExtra(Intent.EXTRA_TITLE, "thunderbird-credentials.csv")
                try {
                    thunderbirdExportPending = file
                    thunderbirdExportGeneration = VaultSession.generation()
                    startActivityForResult(uriIntent, Constants.INTENT_MAIN_THUNDERBIRD_EXPORT)
                } catch (_: Exception) {
                    file.fill(0); thunderbirdExportPending = null; thunderbirdExportGeneration = -1L
                    showVaultFeedback(R.string.thunderbird_export_failed, selectionGeneration)
                }
            },
            onDismiss = closeHost,
            strings = AndroidSharedProgressStrings.of(this)
        )
        thunderbirdExportSelectionDialog = host
        host.show()
    }

    private fun saveThunderbirdExport(uri: Uri) {
        val bytes = thunderbirdExportPending ?: return
        thunderbirdExportPending = null
        val generation = thunderbirdExportGeneration
        thunderbirdExportGeneration = -1L
        val authorized = VaultSession.isCurrent(generation) && VaultSession.getKey() != null
        val saved = authorized && try {
            StorageAccessHelper.saveFile(this, uri, bytes, java.util.function.BooleanSupplier {
                VaultSession.isCurrent(generation) && VaultSession.getKey() != null
            })
        } catch (_: Exception) { false }
        bytes.fill(0)
        if (!saved) StorageAccessHelper.deleteContentFile(this, uri)
        showVaultFeedback(if (saved) R.string.thunderbird_export_success else R.string.thunderbird_export_failed, generation)
    }

    private fun chooseLinScpImport() {
        if (VaultSession.getKey() == null) return
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
        try { startActivityForResult(intent, Constants.INTENT_MAIN_LINSCP_IMPORT) }
        catch (_: Exception) { showVaultFeedback(R.string.linscp_import_failed) }
    }

    private fun resumeLinScpOperation() {
        val uri = linScpPendingUri ?: return
        val current = adapter ?: return
        if (authenticationPending || introPending || VaultSession.getKey() == null ||
            current.encryptionKey !== VaultSession.getKey() || inactivityRelockExpired()) return
        linScpPendingUri = null
        importLinScpDocument(uri)
    }

    private fun importLinScpDocument(uri: Uri) {
        val promptGeneration = VaultSession.generation()
        val bytes = try {
            getContentResolver().openInputStream(uri).use { BoundedInputReader.read(it, LinScpCredentials.MAX_FILE_BYTES) }
        } catch (_: Exception) {
            showVaultFeedback(R.string.linscp_import_failed, promptGeneration)
            return
        }
        if (LinScpCredentials.isEncryptedVault(bytes)) {
            promptLinScpSecret(bytes, R.string.linscp_backup_password) { secretText ->
                if (!VaultSession.isCurrent(promptGeneration) || VaultSession.getKey() == null) return@promptLinScpSecret
                finishLinScpImport(LinScpCredentials.importBytes(bytes, password = secretText))
            }
        } else if (LinScpCredentials.needsSessionMasterKey(bytes)) {
            promptLinScpSecret(bytes, R.string.linscp_master_key_prompt) { keyText ->
                if (!VaultSession.isCurrent(promptGeneration) || VaultSession.getKey() == null) return@promptLinScpSecret
                val keyBytes = keyText.toByteArray(java.nio.charset.StandardCharsets.US_ASCII)
                try {
                    finishLinScpImport(LinScpCredentials.importBytes(bytes, masterKeyBytes = keyBytes))
                } finally {
                    keyBytes.fill(0)
                }
            }
        } else {
            try {
                finishLinScpImport(LinScpCredentials.importBytes(bytes))
            } catch (_: Exception) {
                showVaultFeedback(R.string.linscp_import_failed, promptGeneration)
            } finally {
                bytes.fill(0)
            }
        }
    }

    private fun promptLinScpSecret(bytes: ByteArray, titleRes: Int, onSubmitted: (String) -> Unit) {
        val view = composeVaultView
        val generation = VaultSession.generation()
        if (view == null || VaultSession.getKey() == null) { bytes.fill(0); return }
        val request = Any()
        view.showLinScpRead(request, getString(titleRes), dispose = { bytes.fill(0) }) { secret ->
            if (!view.ownsLinScpRead(request) || composeVaultView !== view ||
                !VaultSession.isCurrent(generation) || VaultSession.getKey() == null) {
                "The session changed. Close and reopen import."
            } else try {
                onSubmitted(secret)
                null
            } catch (_: Exception) {
                // The shared form clears the submitted secret. Keep bytes for an explicit retry.
                "Could not read the file. Check the password or master key and try again."
            }
        }
    }

    private fun finishLinScpImport(incoming: ArrayList<Entry>) {
        val view = composeVaultView
        val current = adapter
        val generation = VaultSession.generation()
        val dispose = { incoming.forEach { it.destroy() }; incoming.clear() }
        if (view == null || current == null || VaultSession.getKey() == null ||
            current.encryptionKey !== VaultSession.getKey()) { dispose(); return }
        if (incoming.isEmpty()) {
            dispose()
            // Secret-protected input reports through its common retry form; plain input through
            // the caller's shared page feedback. Never emit behind a still-open secret form.
            throw IllegalArgumentException("No importable entries")
        }
        val request = Any()
        val labels = incoming.map { "[${if (it.isSshKey()) "Key" else "Session"}] ${it.getLabel()}" }
        view.showLinScpImport(request, labels, dispose) { selected ->
            if (!view.ownsLinScpImport(request) || composeVaultView !== view || adapter !== current ||
                !VaultSession.isCurrent(generation) || VaultSession.getKey() == null ||
                current.encryptionKey !== VaultSession.getKey()) {
                "The session changed. Close and reopen import."
            } else if (selected.isEmpty() || selected.any { it !in incoming.indices }) {
                "Select at least one key or session."
            } else {
                // The installer consumes its input, even on failure. Keep staged originals for retry.
                val chosen = ArrayList<Entry>()
                try {
                    incoming.forEachIndexed { index, entry -> if (index in selected) chosen.add(entry.detachedCopy()) }
                } catch (_: Exception) {
                    chosen.forEach { it.destroy() }; chosen.clear()
                }
                if (chosen.isEmpty()) "Could not prepare the selected entries. Reopen import."
                else {
                    val hasKeys = chosen.any { it.isSshKey() }
                    val result = try { current.importEntries(chosen) } catch (_: Exception) { null }
                    if (result != null) {
                        showVaultFeedback(R.string.linscp_import_success, generation)
                        val category = if (hasKeys) EntryListPresentation.Category.SSH_KEYS else EntryListPresentation.Category.PASSWORDS
                        findViewById<TabLayout>(R.id.entry_categories)?.getTabAt(category.ordinal)?.select()
                        null
                    } else "Could not save the selected entries. Check storage and try again."
                }
            }
        }
    }

    private fun chooseLinScpExport() {
        val entries = adapter?.getEntries()?.filter { it.isSshKey() || it.isPassword() } ?: emptyList()
        if (entries.isEmpty()) {
            showVaultFeedback(R.string.linscp_export_empty)
            return
        }
        val view = composeVaultView ?: return
        if (VaultSession.getKey() == null) return
        val selectionGeneration = VaultSession.generation()
        val request = Any()
        val labels = entries.map { entry ->
            val kind = if (entry.isSshKey()) "Key" else "Session"
            val host = entry.getIssuer()
            if (host.isNotBlank()) "[$kind] ${entry.getLabel()} ($host)" else "[$kind] ${entry.getLabel()}"
        }
        view.showLinScpExport(request, labels) { selected, plainText, password, confirmation ->
            if (!view.ownsLinScpExport(request) || composeVaultView !== view ||
                !VaultSession.isCurrent(selectionGeneration) || VaultSession.getKey() == null) {
                "The session changed. Close and reopen export."
            } else if (selected.isEmpty() || selected.any { it !in entries.indices } ||
                (!plainText && (password.isEmpty() || password != confirmation))) {
                "Select entries and enter matching passwords, or explicitly choose plain text."
            } else {
                val chosen = entries.filterIndexed { index, _ -> index in selected }
                if (prepareLinScpExport(chosen, selectionGeneration, if (plainText) null else password)) null
                else "Could not prepare the export. Check the entries and try again."
            }
        }
    }

    private fun prepareLinScpExport(chosen: List<Entry>, generation: Long, password: String?): Boolean {
        if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) return false
        val current = adapter?.getEntries() ?: return false
        if (chosen.isEmpty() || chosen.any { selected -> current.none { it === selected } }) return false
        val plainText = password == null // Only explicit plain-text selection passes null; blank is not opt-in.
        val bytes = try {
            if (plainText) LinScpCredentials.exportPlain(chosen) else LinScpCredentials.exportVault(chosen, password!!)
        } catch (_: Exception) {
            return false // The shared export form renders the retry failure.
        }
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(if (plainText) "application/json" else "application/octet-stream")
            .putExtra(Intent.EXTRA_TITLE, LinScpCredentials.exportFilename(plainText = plainText))
        try {
            linScpExportPending?.fill(0); linScpExportPending = bytes
            linScpExportGeneration = generation
            startActivityForResult(intent, Constants.INTENT_MAIN_LINSCP_EXPORT)
            return true
        } catch (_: Exception) {
            bytes.fill(0); linScpExportPending = null; linScpExportGeneration = -1L
            return false
        }
    }

    private fun saveLinScpExport(uri: Uri) {
        val bytes = linScpExportPending ?: return
        linScpExportPending = null
        val generation = linScpExportGeneration
        linScpExportGeneration = -1L
        val authorized = VaultSession.isCurrent(generation) && VaultSession.getKey() != null
        val saved = authorized && try {
            StorageAccessHelper.saveFile(this, uri, bytes, java.util.function.BooleanSupplier {
                VaultSession.isCurrent(generation) && VaultSession.getKey() != null
            })
        } catch (_: Exception) { false }
        bytes.fill(0)
        if (!saved) StorageAccessHelper.deleteContentFile(this, uri)
        showVaultFeedback(if (saved) R.string.linscp_export_success else R.string.linscp_export_failed, generation)
    }

    /**
     * Exports revealed browser-imported passwords by dialect/column snapshot group (or stored
     * password archives when only archives are revealed). Single-entry exports are not offered;
     * [entry] must be null.
     */
    fun requestPasswordCsvExport(entry: Entry?) {
        if (entry != null) return
        val current = adapter ?: return
        val generation = VaultSession.generation()
        if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) return
        val revealed = current.getEntries().filter { current.isEntryRevealed(it) }
        val candidates = revealed.map { it to PasswordCsvExport.support(it) }
        val exportable = candidates.filter { it.second is PasswordCsvExport.Support.Exportable }
        val archives = revealed.filter { it.isPasswordArchive() }
        val foreignCount = candidates.count { it.second === PasswordCsvExport.Support.Foreign }
        if (exportable.isEmpty()) {
            if (archives.isNotEmpty()) {
                passwordExportPrompt?.dismiss()
                var archiveHost: ArchiveExportComposeView? = null
                val closeArchiveHost = {
                    val h = archiveHost
                    if (passwordExportPrompt === h) passwordExportPrompt = null
                    h?.dismiss()
                    Unit
                }
                archiveHost = ArchiveExportComposeView(
                    activity = this,
                    labels = archives.map { it.getLabel().ifBlank { "passwords.bin" } },
                    strings = AndroidArchiveExportStrings.of(this),
                    onSelect = { index ->
                        closeArchiveHost()
                        if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) return@ArchiveExportComposeView
                        val chosenArchive = archives.getOrNull(index) ?: return@ArchiveExportComposeView
                        if (current.isEntryRevealed(chosenArchive)) {
                            requestPasswordArchiveExport(chosenArchive)
                        }
                    },
                    onDismiss = closeArchiveHost
                )
                passwordExportPrompt = archiveHost
                archiveHost.show()
                return
            }
            showVaultFeedback(R.string.password_export_csv_foreign, generation)
            return
        }
        val grouped = linkedMapOf<Pair<PasswordCsvExport.Dialect, List<String>>, MutableList<Entry>>()
        for ((item, support) in exportable) {
            val dialect = (support as PasswordCsvExport.Support.Exportable).dialect
            val columns = item.getPasswordFields().columns().map { it.trim().lowercase(Locale.ROOT) }
            grouped.getOrPut(dialect to columns) { ArrayList() }.add(item)
        }
        val groupList = grouped.entries.toList()
        fun confirmGroupExport(groupEntries: List<Entry>, dialect: PasswordCsvExport.Dialect) {
            val browser = PasswordCsvExport.browserName(dialect)
            val title = getString(R.string.password_export_csv, browser)
            passwordExportPrompt?.dismiss()
            var host: DeleteConfirmationComposeView? = null
            val closeHost = {
                val h = host
                if (passwordExportPrompt === h) passwordExportPrompt = null
                h?.dismiss()
                Unit
            }
            host = DeleteConfirmationComposeView(
                activity = this,
                title = title,
                message = getString(R.string.password_export_csv_warning, browser),
                confirmLabel = getString(android.R.string.ok),
                dismissLabel = getString(android.R.string.cancel),
                onConfirm = {
                    closeHost()
                    if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) return@DeleteConfirmationComposeView
                    val chosen = groupEntries.filter { current.isEntryRevealed(it) }
                    if (chosen.isEmpty()) {
                        showVaultFeedback(R.string.password_export_csv_foreign, generation)
                        return@DeleteConfirmationComposeView
                    }
                    val bytes = try { PasswordCsvExport.exportCsv(chosen, dialect) }
                        catch (_: Exception) {
                            showVaultFeedback(R.string.password_export_csv_failed, generation)
                            return@DeleteConfirmationComposeView
                        }
                    val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("text/csv")
                        .putExtra(Intent.EXTRA_TITLE, if (entry != null) "${entry.getLabel()}.csv" else "passwords.csv")
                    try {
                        passwordCsvExportPending = bytes
                        passwordCsvExportGeneration = generation
                        startActivityForResult(intent, Constants.INTENT_MAIN_PASSWORD_CSV_EXPORT)
                    } catch (_: Exception) {
                        bytes.fill(0)
                        passwordCsvExportPending = null
                        passwordCsvExportGeneration = -1L
                        showVaultFeedback(R.string.password_export_csv_failed, generation)
                    }
                },
                onDismiss = closeHost
            )
            passwordExportPrompt = host
            host.show()
        }
        if (groupList.size == 1 && foreignCount == 0 && archives.isEmpty()) {
            val only = groupList[0]
            confirmGroupExport(only.value, only.key.first)
            return
        }
        passwordExportPrompt?.dismiss()
        var chooser: PasswordExportComposeView? = null
        val closeChooser = {
            val h = chooser
            if (passwordExportPrompt === h) passwordExportPrompt = null
            h?.dismiss()
            Unit
        }
        val chooserStrings = AndroidPasswordExportStrings.of(this)
        chooser = PasswordExportComposeView(
            activity = this,
            groups = groupList.mapIndexed { index, group ->
                chooserStrings.groupLabel(
                    index + 1, PasswordCsvExport.browserName(group.key.first), group.value.size
                )
            },
            foreign = foreignCount,
            archives = archives.size,
            strings = chooserStrings,
            onSelect = { index ->
                closeChooser()
                if (!VaultSession.isCurrent(generation) || VaultSession.getKey() == null) return@PasswordExportComposeView
                val selected = groupList.getOrNull(index) ?: return@PasswordExportComposeView
                confirmGroupExport(selected.value, selected.key.first)
            },
            onDismiss = closeChooser
        )
        passwordExportPrompt = chooser
        chooser.show()
    }

    private fun savePasswordCsvExport(uri: Uri) {
        val bytes = passwordCsvExportPending ?: return
        passwordCsvExportPending = null
        val generation = passwordCsvExportGeneration
        passwordCsvExportGeneration = -1L
        val authorized = VaultSession.isCurrent(generation) && VaultSession.getKey() != null
        val saved = authorized && try {
            StorageAccessHelper.saveFile(this, uri, bytes, java.util.function.BooleanSupplier {
                VaultSession.isCurrent(generation) && VaultSession.getKey() != null
            })
        } catch (_: Exception) { false }
        bytes.fill(0)
        if (!saved) StorageAccessHelper.deleteContentFile(this, uri)
        showVaultFeedback(if (saved) R.string.password_export_csv_success else R.string.password_export_csv_failed, generation)
    }

    @Suppress("SameParameterValue")
    private fun showOpenFileSelector(intentId: Int, reportFailure: Boolean = true): Boolean {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        intent.addCategory(Intent.CATEGORY_OPENABLE)
        intent.setType("image/*")
        return try {
            startActivityForResult(intent, intentId)
            true
        } catch (error: ActivityNotFoundException) {
            if (reportFailure) showVaultFeedback(R.string.backup_toast_file_selection_failed)
            false
        } catch (error: SecurityException) {
            if (reportFailure) showVaultFeedback(R.string.backup_toast_file_selection_failed)
            false
        }
    }

    /** Imports a standard provisioning QR or a Google Authenticator export QR. */
    private fun addQRCode(result: String?) {
        if (TextUtils.isEmpty(result)) {
            if (migrationCollector != null) showMigrationProgress()
            return
        }
        if (GoogleAuthenticatorMigration.isMigration(result)) {
            addMigrationQRCode(result)
            return
        }
        if (migrationCollector != null) {
            showMigrationProgress(R.string.google_import_expected_qr)
            return
        }
        var parsedEntry: Entry? = null
        val epoch = VaultSession.generation()
        try {
            val entry = Entry(result)
            parsedEntry = entry
            synchronized(VaultSession.MutationLock) {
                val currentAdapter = adapter
                val key = VaultSession.getKey()
                if (!VaultSession.isCurrent(epoch) || key == null || currentAdapter == null ||
                        currentAdapter.encryptionKey !== key) {
                    entry.destroy()
                } else {
                    val issuer = entry.getIssuer().trim()
                    if (currentAdapter.hasIssuer(issuer)) {
                        showDuplicateIssuerConfirmation(entry, issuer)
                    } else {
                        saveImportedEntry(entry, epoch, R.string.toast_invalid_qr_code)
                    }
                }
                parsedEntry = null // The dialog or save path has consumed the entry.
            }
        } catch (_: Exception) {
            parsedEntry?.destroy()
            showVaultFeedback(R.string.toast_invalid_qr_code, epoch)
        }
    }

    /** Opens the shared Compose OTP/migration URI import dialog from the creation flow. */
    private fun openUriImportDialog() {
        if (isFinishing() || VaultSession.getKey() == null || adapter?.encryptionKey !== VaultSession.getKey()) return
        uriImportPrompt?.dismiss()
        uriImportPrompt = null
        var handingOffToMigrationConfirm = false
        var host: UriImportComposeView? = null
        val closeHost = {
            val h = host
            if (uriImportPrompt === h) uriImportPrompt = null
            h?.dismiss()
            Unit
        }
        val dialog = UriImportComposeView(
            activity = this,
            strings = AndroidUriImportStrings.of(this),
            onChooseImage = {
                if (migrationCollector != null) {
                    handingOffToMigrationConfirm = true
                    awaitingMigrationQr = true
                }
                closeHost()
                val collecting = migrationCollector != null
                if (!showOpenFileSelector(Constants.INTENT_MAIN_QR_OPEN_IMAGE, reportFailure = !collecting) && collecting) {
                    awaitingMigrationQr = false
                    showMigrationProgress(R.string.backup_toast_file_selection_failed)
                }
            },
            onScanCamera = {
                if (migrationCollector != null) {
                    handingOffToMigrationConfirm = true
                    awaitingMigrationQr = true
                }
                closeHost()
                try {
                    scanQRCode()
                } catch (_: RuntimeException) {
                    awaitingMigrationQr = false
                    if (migrationCollector != null) showMigrationProgress(R.string.google_import_scan_failed)
                    else showVaultFeedback(R.string.google_import_scan_failed)
                }
            },
            onSubmit = { rawUri, allowAdditional ->
                val trimmed = rawUri.trim()
                if (trimmed.isEmpty()) {
                    getString(R.string.toast_invalid_qr_code)
                } else if (GoogleAuthenticatorMigration.isMigration(trimmed)) {
                    submitMigrationUriFromDialog(trimmed, host, onCompleted = {
                        handingOffToMigrationConfirm = true
                        closeHost()
                    })
                } else if (migrationCollector != null) {
                    getString(R.string.google_import_expected_qr)
                } else {
                    var parsedEntry: Entry? = null
                    val epoch = VaultSession.generation()
                    try {
                        val entry = Entry(trimmed)
                        parsedEntry = entry
                        synchronized(VaultSession.MutationLock) {
                            val currentAdapter = adapter
                            val key = VaultSession.getKey()
                            if (isFinishing() || !VaultSession.isCurrent(epoch) || key == null ||
                                currentAdapter == null || currentAdapter.encryptionKey !== key) {
                                entry.destroy()
                                parsedEntry = null
                                closeHost()
                                null
                            } else {
                                val issuer = entry.getIssuer().trim()
                                if (!allowAdditional && currentAdapter.hasIssuer(issuer)) {
                                    entry.destroy()
                                    parsedEntry = null
                                    getString(R.string.dialog_msg_duplicate_issuer, issuer)
                                } else {
                                    saveImportedEntry(entry, epoch, R.string.toast_invalid_qr_code)
                                    parsedEntry = null
                                    showEntryCategory(entry)
                                    closeHost()
                                    null
                                }
                            }
                        }
                    } catch (_: Exception) {
                        parsedEntry?.destroy()
                        getString(R.string.toast_invalid_qr_code)
                    }
                }
            },
            onDismiss = closeHost
        )
        dialog.collectingBatch = migrationCollector != null
        dialog.setOnDismissListener {
            if (uriImportPrompt === dialog) uriImportPrompt = null
            if (!handingOffToMigrationConfirm && dialog.collectingBatch) {
                dismissMigrationImport()
            }
        }
        host = dialog
        uriImportPrompt = dialog
        dialog.show()
    }

    private fun submitMigrationUriFromDialog(
        contents: String,
        host: UriImportComposeView?,
        onCompleted: () -> Unit
    ): String? {
        val epoch = VaultSession.generation()
        val parsed = GoogleAuthenticatorMigration.parse(contents)
        if (parsed is MigrationParseResult.Failure) {
            val message = if (parsed.error == MigrationError.UNSUPPORTED)
                R.string.google_import_unsupported else R.string.google_import_invalid
            return getString(message)
        }
        val payload = (parsed as MigrationParseResult.Success).payload
        synchronized(VaultSession.MutationLock) {
            val key = VaultSession.getKey()
            if (isFinishing() || !VaultSession.isCurrent(epoch) || key == null || adapter?.encryptionKey !== key) {
                payload.close()
                dismissMigrationImport()
                onCompleted()
                return null
            }
            var collector = migrationCollector
            if (collector == null) {
                dismissPendingImport()
                dismissMigrationImport()
                collector = MigrationBatchCollector(epoch)
                migrationCollector = collector
            }
            return when (collector.add(payload, VaultSession.generation(), true)) {
                MigrationBatchStatus.ADDED -> {
                    host?.collectingBatch = true
                    getString(R.string.google_import_progress, collector.received, collector.expected)
                }
                MigrationBatchStatus.DUPLICATE -> {
                    host?.collectingBatch = true
                    getString(R.string.google_import_already_scanned)
                }
                MigrationBatchStatus.DIFFERENT_EXPORT -> {
                    host?.collectingBatch = true
                    getString(R.string.google_import_wrong_batch)
                }
                MigrationBatchStatus.TOO_MANY -> {
                    dismissMigrationImport()
                    host?.collectingBatch = false
                    getString(R.string.google_import_too_many)
                }
                MigrationBatchStatus.STALE -> {
                    dismissMigrationImport()
                    onCompleted()
                    null
                }
                MigrationBatchStatus.COMPLETE -> {
                    val accounts = try {
                        collector.takeAccounts(VaultSession.generation(), true)
                    } catch (_: RuntimeException) {
                        dismissMigrationImport()
                        host?.collectingBatch = false
                        return getString(R.string.google_import_invalid)
                    }
                    migrationCollector = null
                    host?.collectingBatch = false
                    if (accounts == null) {
                        dismissMigrationImport()
                        onCompleted()
                        return null
                    }
                    val entries = ArrayList<Entry>()
                    try {
                        accounts.forEach { entries.add(Entry(it)) }
                        onCompleted()
                        showMigrationConfirmation(entries, epoch)
                        null
                    } catch (_: RuntimeException) {
                        entries.forEach { it.destroy() }
                        getString(R.string.google_import_invalid)
                    } finally {
                        accounts.forEach { it.close() }
                    }
                }
            }
        }
    }

    /** Accumulates only matching export parts and never commits a partial batch. */
    private fun addMigrationQRCode(contents: String?) {
        val epoch = VaultSession.generation()
        val parsed = GoogleAuthenticatorMigration.parse(contents)
        if (parsed is MigrationParseResult.Failure) {
            val message = if (parsed.error == MigrationError.UNSUPPORTED)
                R.string.google_import_unsupported else R.string.google_import_invalid
            if (migrationCollector != null) showMigrationProgress(message)
            else showVaultFeedback(message, epoch)
            return
        }
        val payload = (parsed as MigrationParseResult.Success).payload
        synchronized(VaultSession.MutationLock) {
            val key = VaultSession.getKey()
            if (isFinishing() || !VaultSession.isCurrent(epoch) || key == null || adapter?.encryptionKey !== key) {
                payload.close()
                dismissMigrationImport()
                return
            }
            var collector = migrationCollector
            if (collector == null) {
                dismissPendingImport()
                dismissMigrationImport()
                collector = MigrationBatchCollector(epoch)
                migrationCollector = collector
            }
            when (collector.add(payload, VaultSession.generation(), true)) {
                MigrationBatchStatus.ADDED -> showMigrationProgress()
                MigrationBatchStatus.DUPLICATE -> {
                    showMigrationProgress(R.string.google_import_already_scanned)
                }
                MigrationBatchStatus.DIFFERENT_EXPORT -> {
                    showMigrationProgress(R.string.google_import_wrong_batch)
                }
                MigrationBatchStatus.TOO_MANY -> {
                    dismissMigrationImport()
                    showVaultFeedback(R.string.google_import_too_many, epoch)
                }
                MigrationBatchStatus.STALE -> dismissMigrationImport()
                MigrationBatchStatus.COMPLETE -> {
                    val accounts = try {
                        collector.takeAccounts(VaultSession.generation(), true)
                    } catch (_: RuntimeException) {
                        dismissMigrationImport()
                        showVaultFeedback(R.string.google_import_invalid, epoch)
                        return
                    }
                    migrationCollector = null
                    if (accounts == null) {
                        dismissMigrationImport()
                        return
                    }
                    val entries = ArrayList<Entry>()
                    try {
                        accounts.forEach { entries.add(Entry(it)) }
                        showMigrationConfirmation(entries, epoch)
                    } catch (_: RuntimeException) {
                        entries.forEach { it.destroy() }
                        showVaultFeedback(R.string.google_import_invalid, epoch)
                    } finally {
                        accounts.forEach { it.close() }
                    }
                }
            }
        }
    }

    /** Offers either camera or image input for the next part; cancellation wipes the batch. */
    private fun showMigrationProgress(feedbackId: Int? = null) {
        val collector = migrationCollector ?: return
        if (isFinishing() || VaultSession.getKey() == null || adapter?.encryptionKey !== VaultSession.getKey()) {
            dismissMigrationImport()
            return
        }
        val previous = activeMigrationDialog
        activeMigrationDialog = null
        previous?.dismiss()
        val epoch = VaultSession.generation()
        lateinit var dialog: SingleChoiceSelectionComposeView
        val cancel = {
            if (activeMigrationDialog === dialog) {
                activeMigrationDialog = null
                dismissMigrationImport()
            }
            dialog.dismiss()
        }
        dialog = SingleChoiceSelectionComposeView(this,
            title = getString(R.string.google_import_title),
            message = getString(R.string.google_import_progress, collector.received, collector.expected) +
                (feedbackId?.let { "\n\n" + getString(it) } ?: ""),
            items = listOf(getString(R.string.button_scan_qr), getString(R.string.button_qr_from_image)),
            initialSelected = 0, confirmLabel = getString(android.R.string.ok), dismissLabel = getString(android.R.string.cancel),
            onConfirm = { index ->
                if (activeMigrationDialog === dialog && migrationCollector === collector && !isFinishing() &&
                    VaultSession.isCurrent(epoch) && VaultSession.getKey() != null && adapter?.encryptionKey === VaultSession.getKey()) {
                    activeMigrationDialog = null
                    dialog.dismiss()
                    awaitingMigrationQr = true
                    if (index == 0) {
                        try { scanQRCode() } catch (_: RuntimeException) {
                            awaitingMigrationQr = false
                            showMigrationProgress(R.string.google_import_scan_failed)
                        }
                    } else if (!showOpenFileSelector(Constants.INTENT_MAIN_QR_OPEN_IMAGE, reportFailure = false)) {
                        awaitingMigrationQr = false
                        showMigrationProgress(R.string.backup_toast_file_selection_failed)
                    }
                } else cancel()
            }, onDismiss = cancel)
        activeMigrationDialog = dialog
        dialog.setOnDismissListener { if (activeMigrationDialog === dialog) { activeMigrationDialog = null; dismissMigrationImport() } }
        dialog.show()
    }

    /** Displays account names but never the exported secrets. */
    private fun migrationPreview(entries: List<Entry>): String {
        // One line per imported account through the shared name rule: a name carrying a line or
        // paragraph separator would otherwise forge an extra line in this list. The 100-character
        // bound is this preview's own, because twelve rows share one message.
        val names = entries.take(12).map { entry ->
            AccountName.of(entry.getIssuer(), entry.getLabel(),
                getString(R.string.google_import_unnamed), maxChars = 100)
        }.toMutableList()
        if (entries.size > names.size) names.add(getString(R.string.google_import_more, entries.size - names.size))
        return getString(R.string.google_import_confirm, entries.size) + "\n\n" + names.joinToString("\n") +
            "\n\n" + getString(R.string.google_import_duplicate_notice)
    }

    /** Owns the complete batch until confirmation, dismissal, activity destruction or lock. */
    private fun showMigrationConfirmation(entries: ArrayList<Entry>, epoch: Long) {
        synchronized(VaultSession.MutationLock) {
            val key = VaultSession.getKey()
            if (isFinishing() || !VaultSession.isCurrent(epoch) || key == null || adapter?.encryptionKey !== key) {
                entries.forEach { it.destroy() }
                return
            }
            val previous = activeMigrationDialog
            activeMigrationDialog = null
            previous?.dismiss()
            val pending = PendingMigrationImport(entries, epoch)
            try {
                lateinit var dialog: DeleteConfirmationComposeView
                dialog = DeleteConfirmationComposeView(this,
                    title = getString(R.string.google_import_title), message = migrationPreview(entries),
                    confirmLabel = getString(R.string.google_import_button), dismissLabel = getString(android.R.string.cancel),
                    onConfirm = {
                        if (activeMigrationDialog !== dialog || pendingMigrationImport !== pending) return@DeleteConfirmationComposeView
                        synchronized(VaultSession.MutationLock) {
                            val currentKey = VaultSession.getKey()
                            val currentAdapter = adapter
                            val authorized = !isFinishing() && currentKey != null &&
                                currentAdapter != null && currentAdapter.encryptionKey === currentKey
                            val confirmed = pending.take(VaultSession.generation(), authorized)
                            if (confirmed != null && currentAdapter != null) {
                                try {
                                    val outcome = currentAdapter.importEntries(confirmed)
                                    if (outcome == null) {
                                        showVaultFeedback(R.string.google_import_save_failed, epoch)
                                    } else {
                                        refreshTags()
                                        showVaultFeedback(getString(R.string.google_import_finished,
                                            outcome.added, outcome.skipped), epoch)
                                    }
                                } catch (_: RuntimeException) {
                                    showVaultFeedback(R.string.google_import_save_failed, epoch)
                                }
                            }
                        }
                        pending.close()
                        if (pendingMigrationImport === pending) pendingMigrationImport = null
                        if (activeMigrationDialog === dialog) activeMigrationDialog = null
                        dialog.dismiss()
                    }
                    , onDismiss = {
                        pending.close()
                        if (pendingMigrationImport === pending) pendingMigrationImport = null
                        if (activeMigrationDialog === dialog) activeMigrationDialog = null
                        dialog.dismiss()
                    })
                pendingMigrationImport = pending
                activeMigrationDialog = dialog
                dialog.setOnDismissListener {
                    pending.close()
                    if (pendingMigrationImport === pending) pendingMigrationImport = null
                    if (activeMigrationDialog === dialog) activeMigrationDialog = null
                }
                dialog.show()
            } catch (error: RuntimeException) {
                if (pendingMigrationImport === pending) dismissMigrationImport() else pending.close()
                throw error
            }
        }
    }

    /** Clears every owned account before a dialog can deliver a delayed callback. */
    private fun dismissMigrationImport() {
        awaitingMigrationQr = false
        migrationCollector?.close()
        migrationCollector = null
        pendingMigrationImport?.close()
        pendingMigrationImport = null
        val dialog = activeMigrationDialog
        activeMigrationDialog = null
        dialog?.dismiss()
    }

    private fun showDuplicateIssuerConfirmation(entry: Entry, issuer: String) {
        showImportConfirmation(entry, VaultSession.generation(), R.string.dialog_title_duplicate_issuer,
            getString(R.string.dialog_msg_duplicate_issuer, issuer), R.string.button_add_anyway,
            R.string.toast_invalid_qr_code)
    }

    /** Owns the parsed entry until it is confirmed, cancelled, dismissed, locked or destroyed. */
    private fun showImportConfirmation(entry: Entry, epoch: Long, title: Int, message: String,
                                       positiveButton: Int, failureMessage: Int) {
        synchronized(VaultSession.MutationLock) {
            val key = VaultSession.getKey()
            if (isFinishing() || !VaultSession.isCurrent(epoch) || key == null ||
                    adapter?.encryptionKey !== key) {
                entry.destroy()
                return
            }
            dismissPendingImport()
            val pending = PendingEntryImport(entry, epoch)
            try {
                var dialogRef: DeleteConfirmationComposeView? = null
                val dialog = DeleteConfirmationComposeView(
                    activity = this,
                    title = getString(title),
                    message = message,
                    confirmLabel = getString(positiveButton),
                    dismissLabel = getString(android.R.string.cancel),
                    onConfirm = {
                        synchronized(VaultSession.MutationLock) {
                            val currentKey = VaultSession.getKey()
                            val authorized = !isFinishing() && currentKey != null &&
                                    adapter?.encryptionKey === currentKey
                            val confirmed = pending.take(VaultSession.generation(), authorized)
                            dialogRef?.dismiss()
                            if (confirmed != null) saveImportedEntry(confirmed, epoch, failureMessage)
                        }
                    },
                    onDismiss = { dialogRef?.dismiss() }
                )
                dialogRef = dialog
                pendingImport = pending
                activeImportDialog = dialog
                dialog.setOnDismissListener {
                    pending.close()
                    if (pendingImport === pending) pendingImport = null
                    if (activeImportDialog === dialog) activeImportDialog = null
                }
                dialog.show()
            } catch (error: RuntimeException) {
                if (pendingImport === pending) dismissPendingImport() else pending.close()
                throw error
            }
        }
    }

    /** Clears the secret before dismissing; Android may deliver the dismiss callback later. */
    private fun dismissPendingImport() {
        pendingImport?.close()
        pendingImport = null
        val dialog = activeImportDialog
        activeImportDialog = null
        dialog?.dismiss()
    }

    /** Takes ownership and rechecks the original session at the mutation boundary. */
    private fun saveImportedEntry(entry: Entry, epoch: Long, failureMessage: Int) {
        var transferredToAdapter = false
        try {
            synchronized(VaultSession.MutationLock) {
                val currentAdapter = adapter
                val key = VaultSession.getKey()
                if (isFinishing() || !VaultSession.isCurrent(epoch) || key == null ||
                        currentAdapter == null || currentAdapter.encryptionKey !== key) {
                    entry.destroy()
                    return
                }
                EntryUsage.markImported(entry)
                currentAdapter.addEntry(entry)
                transferredToAdapter = true
                refreshTags()
            }
        } catch (_: Exception) {
            if (!transferredToAdapter) entry.destroy()
            showVaultFeedback(failureMessage, epoch)
        }
    }

    /** Locks the app when it is sent to the background (if enabled). */
    private inner class ProcessLifecycleObserver : DefaultLifecycleObserver {
        override fun onStop(owner: LifecycleOwner) {
            // No key is loaded while the system device-credential challenge is pending.
            if (settings!!.getRelockOnBackground() &&
                    !(authenticationPending && settings!!.getAuthMethod() == AuthMethod.DEVICE))
                VaultSession.lock(SessionLockReason.BACKGROUND)
        }
    }

    public override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (speedDial?.isOpen() == true) {
                speedDial?.close()
                return true
            }

            if (tagsDrawerLayout?.isDrawerOpen(GravityCompat.START) == true) {
                tagsDrawerLayout?.closeDrawer(GravityCompat.START)
                return true
            }

            return super.onKeyDown(keyCode, event)
        }

        return super.onKeyDown(keyCode, event)
    }

    override fun onDestroy() {
        clearVaultFeedbackTimer()
        dismissPendingImport()
        dismissMigrationImport()
        clearPasswordImportState()
        clearThunderbirdImportState()
        emailImportBytes?.fill(0)
        emailImportBytes = null
        emailImportPrompt?.dismiss()
        emailImportPrompt = null
        passwordImportPrompt?.dismiss()
        passwordImportPrompt = null
        autoTimePrompt?.dismiss()
        autoTimePrompt = null
        emailExportSelectionDialog?.dismiss()
        emailExportSelectionDialog = null
        thunderbirdExportSelectionDialog?.dismiss()
        thunderbirdExportSelectionDialog = null
        passwordExportPrompt?.dismiss()
        passwordExportPrompt = null
        toolsPrompt?.dismiss()
        toolsPrompt = null
        storagePrompt?.dismiss()
        storagePrompt = null
        usedTokensPrompt?.dismiss()
        usedTokensPrompt = null
        uriImportPrompt?.dismiss()
        uriImportPrompt = null
        cardDisplayPrompt?.dismiss()
        cardDisplayPrompt = null
        searchFieldsPrompt?.dismiss()
        searchFieldsPrompt = null
        autoLockPrompt?.dismiss()
        autoLockPrompt = null
        cancelActivePasswordChangeTask()
        passwordChangePrompt?.dismiss()
        passwordChangePrompt = null
        vaultUnavailablePrompt?.dismiss()
        vaultUnavailablePrompt = null
        timeoutAnimator?.cancel()
        timeoutAnimator = null
        settings!!.unregisterPreferenceChangeListener(this)
        ProcessLifecycleOwner.get().lifecycle.removeObserver(processObserver)
        adapter?.lockEntries()
        screenTimers?.close()
        if (isFinishing()) {
            if (passwordExportDigest != null && passwordPendingUri != null)
                StorageAccessHelper.deleteContentFile(this, passwordPendingUri)
            if (thunderbirdExportPending != null && thunderbirdPendingUri != null)
                StorageAccessHelper.deleteContentFile(this, thunderbirdPendingUri)
            composeVaultView?.clearLinScpImport()
            linScpExportPending?.fill(0)
            VaultSession.lock()
        }
        super.onDestroy()
    }

    /**
     * Hides the progress bar (also when the global timeout is turned off) and shows the
     * "how to add tokens" hint while the list is empty.
     */
    private fun hideProgressBar() {
        val itemCount = adapter?.getItemCount() ?: 0
        progressBar?.visibility =
            if (settings!!.isHideGlobalTimeoutEnabled() || itemCount <= 0) View.GONE else View.VISIBLE
        emptyListView?.visibility = View.GONE // Empty states are part of the shared frame.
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
        private const val INTENT_SCAN_QR = "com.fairuniversal.offlineotp.intent.SCAN_QR"
        private const val INTENT_IMPORT_QR = "com.fairuniversal.offlineotp.intent.IMPORT_QR"
        private const val INTENT_ENTER_DETAILS = "com.fairuniversal.offlineotp.intent.ENTER_DETAILS"

        /** Duration of token progress bar animations, scaled by the system animator duration scale. */
        @JvmField
        var animatorDuration: Long = 1000
    }
}
