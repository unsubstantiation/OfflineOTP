package com.fairuniversal.offlineotp.Activities

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract

import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.portable.VaultModalKind
import com.fairuniversal.offlineotp.ui.portable.VaultModalNavigation
import com.fairuniversal.offlineotp.ui.portable.VaultModalPort
import com.fairuniversal.offlineotp.Utilities.BoundedInputReader
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.ui.vault.HardwarePageAction
import com.fairuniversal.offlineotp.ui.vault.VaultSecondaryPage
import com.fairuniversal.offlineotp.ui.host.TimedNotice
import com.fairuniversal.offlineotp.Utilities.InputPolicy
import com.fairuniversal.offlineotp.Utilities.PreferencesExport
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.ui.host.VaultPageComposeView
import com.fairuniversal.offlineotp.ui.AndroidSharedProgressStrings
import com.fairuniversal.offlineotp.ui.host.CardDisplayComposeView
import com.fairuniversal.offlineotp.ui.host.AutoLockComposeView
import com.fairuniversal.offlineotp.ui.AndroidAutoLockStrings
import com.fairuniversal.offlineotp.ui.AndroidSharedCardLayoutStrings
import com.fairuniversal.offlineotp.ui.AndroidStorageLocationStrings
import com.fairuniversal.offlineotp.ui.portable.SettingsOverviewSnapshot
import com.fairuniversal.offlineotp.ui.portable.SettingsOverviewProjection
import com.fairuniversal.offlineotp.ui.portable.SettingsOverviewWord
import com.fairuniversal.offlineotp.ui.portable.VaultPageBody
import com.fairuniversal.offlineotp.Utilities.currentAutoLockSeconds
import com.fairuniversal.offlineotp.ui.host.NumericPreferenceComposeView
import com.fairuniversal.offlineotp.ui.host.ComposeDialogHost
import com.fairuniversal.offlineotp.ui.host.PreferencesExportComposeView
import com.fairuniversal.offlineotp.ui.AndroidPreferencesImportStrings
import com.fairuniversal.offlineotp.ui.AndroidPreferencesExportStrings
import com.fairuniversal.offlineotp.ui.host.StorageLocationComposeView
import com.fairuniversal.offlineotp.domain.ExportFileNames

import java.util.Locale

import javax.crypto.SecretKey

/** Settings screen that manages preferences and backup folder access. */
open class SettingsActivity : BaseActivity(), SharedPreferences.OnSharedPreferenceChangeListener {

    private var settingsOverview: VaultPageComposeView? = null
    private var overviewPickerPending = false
    private var overviewGeneration = -1L

    private var prefs: SharedPreferences? = null

    private var encryptionKey: SecretKey? = null
    internal var settingsConfirmationPrompt: ComposeDialogHost? = null
    /**
     * This screen's form slot, governed by the same shared replacement rule as the vault's: one
     * prompt at a time, retired by generation and authorization rather than by slot habit.
     */
    private val settingsModalNavigation = VaultModalNavigation(
        object : VaultModalPort {
            override fun generation() = VaultSession.generation()
            // No session-key gate here beyond the window's own: every flow on this screen already
            // authorizes itself (`isOwned() && overviewSessionReady()`), and adding a
            // second, blunter rule would refuse prompts the screen still admits.
            override fun authorized() = !isFinishing()
            // One visible form slot: whichever kind the policy retires, this is the prompt it means.
            override fun dismiss(kind: VaultModalKind) {
                val host = settingsConfirmationPrompt
                settingsConfirmationPrompt = null
                host?.dismiss()
            }
            override fun clearFeedback() = Unit
        }
    )
    internal fun dismissSettingsPrompts() {
        settingsConfirmationPrompt?.dismiss()
        settingsConfirmationPrompt = null
    }

    internal fun showSettingsPrompt(host: ComposeDialogHost) {
        settingsConfirmationPrompt?.dismiss()
        settingsConfirmationPrompt = host
        host.show()
    }

    /**
     * Tracked-prompt scaffold: dismisses the previously tracked prompt, installs the created host
     * in the slot and clears the slot on every dismiss path. The created prompt receives
     * [closeHost] — an identity-checked dismiss that also clears the slot — and [isOwned] — true
     * while this host is the tracked one — so a stale confirm cannot act on a session it no
     * longer belongs to. A listener clears the slot on every dismiss path. [onDismiss] runs after
     * the slot is cleared — for callers whose dialog owns bytes that must not outlive dismissal.
     */
    private fun <T : ComposeDialogHost> showTrackedSettingsPrompt(
        kind: VaultModalKind = VaultModalKind.SETTINGS_FLOW,
        onDismiss: (() -> Unit)? = null,
        onCreate: (closeHost: () -> Unit, isOwned: () -> Boolean) -> T
    ) {
        // Replacement is the shared policy's, not this scaffold's: a prompt only exists if the
        // session still authorizes it, and building one retires whatever the slot held before.
        settingsModalNavigation.open(kind) {
            var host: T? = null
            val closeHost = {
                val h = host
                if (settingsConfirmationPrompt === h) settingsConfirmationPrompt = null
                h?.dismiss()
                Unit
            }
            val isOwned = { settingsConfirmationPrompt === host }
            val created = onCreate(closeHost, isOwned)
            host = created
            showSettingsPrompt(created)
            created.setOnDismissListener {
                if (settingsConfirmationPrompt === created) settingsConfirmationPrompt = null
                onDismiss?.invoke()
            }
        }
    }

    private val feedbackTimer = TimedNotice()

    private fun showSettingsFeedback(message: Int) = showSettingsFeedback(getString(message))

    private fun showSettingsFeedback(message: String) {
        if (!overviewSessionReady()) return
        val page = settingsOverview ?: return
        feedbackTimer.show(page, message)
    }

    private fun clearSettingsFeedback() {
        feedbackTimer.clear()
    }

    // Only non-secret result metadata crosses the import-triggered recreation.
    private var importFeedback: PreferencesImportFeedback? = null
    private data class PreferencesImportFeedback(val generation: Long, val applied: Int,
        val skipped: Int, val includesSecrets: Boolean)

    private fun saveImportFeedback(state: Bundle) {
        val feedback = importFeedback ?: return
        if (!overviewSessionReady() || !VaultSession.isCurrent(feedback.generation)) return
        state.putLong("settings_import_feedback_generation", feedback.generation)
        state.putInt("settings_import_feedback_applied", feedback.applied)
        state.putInt("settings_import_feedback_skipped", feedback.skipped)
        state.putBoolean("settings_import_feedback_secrets", feedback.includesSecrets)
    }

    private fun restoreImportFeedback(state: Bundle?) {
        if (state == null || !overviewSessionReady()) return
        val generation = state.getLong("settings_import_feedback_generation", -1L)
        val applied = state.getInt("settings_import_feedback_applied", -1)
        val skipped = state.getInt("settings_import_feedback_skipped", -1)
        if (!VaultSession.isCurrent(generation) || applied < 0 || skipped < 0) return
        val success = if (state.getBoolean("settings_import_feedback_secrets", false))
            getString(R.string.preferences_import_success_with_secrets)
        else getString(R.string.preferences_import_success, applied)
        val detail = if (skipped > 0) "\n" + getString(R.string.preferences_import_skipped, skipped) else ""
        showSettingsFeedback(success + detail)
        // Do not republish this handoff into subsequent saved state.
        importFeedback = null
    }

    private companion object {
        const val STATE_SETTINGS_PICKER = "settings_picker_pending"
        const val STATE_ENTRY_COUNT = "settings_entry_count"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setTitle(R.string.settings_activity_title)
        overviewPickerPending = savedInstanceState?.getBoolean(STATE_SETTINGS_PICKER, false) == true

        encryptionKey = VaultSession.getKey()
        if (encryptionKey == null) {
            finish()
            return
        }

        val sharedPreferences = settings!!.preferenceStore()
        prefs = sharedPreferences
        sharedPreferences.registerOnSharedPreferenceChangeListener(this)
        entryCount = getIntent()?.getIntExtra(Constants.EXTRA_VAULT_ENTRY_COUNT, entryCount) ?: entryCount
        overviewGeneration = VaultSession.generation()
        val overview = VaultPageComposeView(this, VaultPageBody.SETTINGS, ::dispatchSettingsOverviewAction)
        pageNavigation.open(VaultSecondaryPage.SETTINGS)
        overview.onBack = { pageNavigation.close(); onSupportNavigateUp() }
        settingsOverview = overview
        // The shared page is this activity's whole content: no stub layout, no toolbar to hide.
        setContentView(overview)
        savedInstanceState?.let { out -> entryCount = out.getInt(STATE_ENTRY_COUNT, entryCount) }
        publishSettingsOverview()
        restoreImportFeedback(savedInstanceState)
        // Consume only a fresh same-session handoff. Recreation must not launch another picker.
        if (savedInstanceState == null) launchRequestedVaultTool()
    }

    /**
     * Opens the hardware page on [action]. The page re-checks the session and the key before it acts,
     * which is why nothing about the hardware state is cached here.
     */
    private fun openHardwarePage(action: String) {
        if (isFinishing() || !VaultSession.isCurrent(overviewGeneration)) return
        startActivity(Intent(this, HardwareKeyActivity::class.java)
            .putExtra(Constants.EXTRA_HARDWARE_PAGE_ACTION, action))
    }

    /** The shared page/back state machine, the same one the desktop workspace runs. */
    private val pageNavigation = com.fairuniversal.offlineotp.ui.vault.VaultPageNavigation()

    private fun overviewSessionReady(): Boolean = VaultSession.isCurrent(overviewGeneration) &&
        encryptionKey != null && VaultSession.getKey() === encryptionKey && !isFinishing()

    private fun publishSettingsOverview() {
        val overview = settingsOverview ?: return
        if (!overviewSessionReady()) return
        val s = settings ?: return
        val locale = com.fairuniversal.offlineotp.ui.AndroidLocale.of(this)
        // The shared facts come from the one Android snapshot assembly the tools menu reads too
        // (DV-15/C4); only the platform-plural auto-lock label is added here.
        val snapshot = com.fairuniversal.offlineotp.ui.AndroidVaultSettingsSnapshot.of(this, s, entryCount, vaultFolderPath())
        val state = SettingsOverviewSnapshot(
            biometricEnabled = snapshot.biometricEnabled,
            autoLockLabel = AndroidAutoLockStrings.of(this).durationLabel(s.currentAutoLockSeconds()),
            revealTimeoutSeconds = snapshot.revealTimeoutSeconds,
            cardLayout = snapshot.cardLayout,
            searchFieldsLabel = snapshot.searchFields.joinToString { it.lowercase(Locale.ROOT) },
            appearanceValue = snapshot.themeMode,
            entryCount = snapshot.entryCount,
            entryFolderPath = snapshot.folderPath)
        val groups = SettingsOverviewProjection.groups(state, locale) { word ->
            getString(when (word) {
                SettingsOverviewWord.AUTO_LOCK -> R.string.menu_main_auto_lock
                SettingsOverviewWord.BIOMETRIC -> R.string.biometric_disable_setting
                SettingsOverviewWord.PANIC -> R.string.settings_title_panic
                SettingsOverviewWord.SCREEN_PRIVACY -> R.string.settings_title_screen_privacy
                SettingsOverviewWord.INPUT_PROTECTION -> R.string.settings_title_input_protection
                SettingsOverviewWord.TAP_TO_REVEAL_TIMEOUT -> R.string.settings_title_tap_to_reveal_timeout
                SettingsOverviewWord.LANG -> R.string.settings_title_lang
                SettingsOverviewWord.CARD_LAYOUT -> R.string.settings_title_card_layout
                SettingsOverviewWord.VAULT_BEHAVIOR -> R.string.settings_title_vault_behavior
                SettingsOverviewWord.TAP_SINGLE -> R.string.settings_title_tap_single
                SettingsOverviewWord.TAP_DOUBLE -> R.string.settings_title_tap_double
                SettingsOverviewWord.SEARCH_INCLUDES -> R.string.settings_title_search_includes
                SettingsOverviewWord.BACKUP_PASSWORD -> R.string.settings_title_backup_password
                SettingsOverviewWord.BACKUP_PASSWORD_SOURCE -> R.string.settings_title_backup_password_source
                SettingsOverviewWord.AUTO_BACKUP_PASSWORD_ENC -> R.string.settings_title_auto_backup_password_enc
                SettingsOverviewWord.BACKUP_FILES -> R.string.settings_title_backup_files
                SettingsOverviewWord.AUTO_BACKUP_KEEP -> R.string.settings_title_auto_backup_keep
                SettingsOverviewWord.BACKUP_LOCATION -> R.string.settings_title_backup_location
                SettingsOverviewWord.STORAGE_LOCATION -> R.string.settings_title_storage_location
                SettingsOverviewWord.PREFERENCES_EXPORT -> R.string.settings_title_preferences_export
                SettingsOverviewWord.PREFERENCES_IMPORT -> R.string.settings_title_preferences_import
                SettingsOverviewWord.LIST -> R.string.hardware_list
                SettingsOverviewWord.COPY -> R.string.hardware_copy
                SettingsOverviewWord.ENROLL -> R.string.hardware_enroll
                SettingsOverviewWord.REMOVE -> R.string.hardware_remove
                SettingsOverviewWord.CHANGE_PASSWORD -> R.string.menu_main_change_password
                SettingsOverviewWord.HIDE_ISSUER -> R.string.settings_title_hide_issuer
                SettingsOverviewWord.ABOUT -> R.string.about_tab_about
                SettingsOverviewWord.APPEARANCE -> R.string.settings_title_appearance
                SettingsOverviewWord.INFO -> R.string.settings_info_entries
            })
        }
        overview.render(
            groups = groups,
            busy = overviewPickerPending,
            locale = locale
        )
    }

    private fun dispatchSettingsOverviewAction(key: String) {
        if (!overviewSessionReady() || overviewPickerPending || settingsConfirmationPrompt != null) return
        com.fairuniversal.offlineotp.ui.portable.BooleanSettingsKind.fromRoute(key)?.let {
            showSharedBooleanSettings(it)
            return
        }
        com.fairuniversal.offlineotp.ui.portable.ChoiceSettingsKind.fromRoute(key)?.let {
            showSharedChoiceSettings(it)
            return
        }
        when (key) {
            "revealTimeout" -> showSharedRevealTimeout()
            "cardLayout" -> showSharedCardDisplay()
            "searchIncludes" -> showSharedSearchFields()
            "autoLock" -> showSharedAutoLock()
            "biometricUnlock" -> showSharedBiometricSelection()
            "hardwareOath" -> openHardwarePage(HardwarePageAction.LIST)
            "hardwareSeedCopy" -> openHardwarePage(HardwarePageAction.COPY)
            "hardwareEnroll" -> openHardwarePage(HardwarePageAction.ENROLL)
            "hardwareRemove" -> openHardwarePage(HardwarePageAction.REMOVE)
            "separateBackupPassword" -> showSharedSeparateBackupPassword()
            "backupPasswordSource" -> showSharedBackupPasswordSource()
            "backupFolder" -> requestBackupAccess()
            "storageLocation" -> showStorageLocation()
            "prefsExport" -> confirmPreferencesExport()
            "prefsImport" -> requestPreferencesImport()
            "appearance" -> openAppearancePrompt()
            "about" -> openAboutPage()
            "passwordChange" -> openPasswordChangePage()
            "hideIssuer" -> toggleSharedHideIssuer()
        }
    }

    private fun showSharedCardDisplay() {
        if (!overviewSessionReady()) return
        showTrackedSettingsPrompt { closeHost, isOwned ->
            CardDisplayComposeView(this,
                flow = com.fairuniversal.offlineotp.ui.AndroidCardDisplaySettings.flow(this, settings!!,
                    isAuthorized = { isOwned() && overviewSessionReady() }),
                onSaved = { closeHost(); publishSettingsOverview() },
                onDismiss = closeHost, strings = AndroidSharedCardLayoutStrings.of(this))
        }
    }

    private fun showSharedAutoLock() {
        if (!overviewSessionReady()) return
        showTrackedSettingsPrompt { closeHost, isOwned ->
            AutoLockComposeView(this,
                flow = com.fairuniversal.offlineotp.ui.AndroidAutoLockSettings.flow(this, settings!!,
                    isAuthorized = { isOwned() && overviewSessionReady() },
                    // This Activity does not own the vault timer; MainActivity reads the committed policy.
                    activateTimer = { true }),
                onSaved = { closeHost(); publishSettingsOverview() }, onDismiss = closeHost,
                strings = AndroidAutoLockStrings.of(this))
        }
    }


    /** Enrollment lives next to the unlock/setup password; Settings only revokes it. */
    private fun showSharedBiometricSelection() {
        if (!overviewSessionReady()) return
        var ownsHost: () -> Boolean = { false }
        val flow = com.fairuniversal.offlineotp.ui.AndroidBiometricDisable.flow(this) {
            ownsHost() && overviewSessionReady()
        }
        if (!flow.available) return
        showTrackedSettingsPrompt { closeHost, isOwned ->
            ownsHost = isOwned
            com.fairuniversal.offlineotp.ui.host.BiometricDisableComposeView(this, flow,
                onDisabled = { message -> closeHost(); publishSettingsOverview(); showSettingsFeedback(message) },
                onDismiss = closeHost)
        }
    }

    private fun showSharedSeparateBackupPassword() {
        if (!overviewSessionReady()) return
        showTrackedSettingsPrompt { closeHost, isOwned ->
            com.fairuniversal.offlineotp.ui.host.BackupPasswordComposeView(this,
                flow = com.fairuniversal.offlineotp.ui.AndroidBackupPasswordSettings.flow(this, settings!!) {
                    isOwned() && overviewSessionReady()
                }, blockAccessibility = settings!!.getBlockAccessibility(), blockAutofill = settings!!.getBlockAutofill(),
                onSaved = { closeHost(); publishSettingsOverview() }, onDismiss = closeHost)
        }
    }

    private fun showSharedBackupPasswordSource() {
        if (!overviewSessionReady()) return
        showTrackedSettingsPrompt { closeHost, isOwned ->
            com.fairuniversal.offlineotp.ui.host.BackupSourceComposeView(this,
                flow = com.fairuniversal.offlineotp.ui.AndroidBackupSourceSettings.flow(this, settings!!) {
                    isOwned() && overviewSessionReady()
                }, onSaved = { closeHost(); publishSettingsOverview() }, onDismiss = closeHost)
        }
    }

    private fun showSharedRevealTimeout() {
        if (!overviewSessionReady()) return
        showTrackedSettingsPrompt { closeHost, isOwned ->
            NumericPreferenceComposeView(this,
                flow = com.fairuniversal.offlineotp.ui.AndroidNumericSettings.revealTimeout(this, settings!!) {
                    isOwned() && overviewSessionReady()
                }, onSaved = { closeHost(); publishSettingsOverview() }, onDismiss = closeHost)
        }
    }

    /** The appearance row: the one shared switch, over this build's stored portable pair. */
    private fun openAppearancePrompt() {
        if (!overviewSessionReady()) return
        showTrackedSettingsPrompt { closeHost, isOwned ->
            com.fairuniversal.offlineotp.ui.host.AppearanceComposeView(this,
                flow = com.fairuniversal.offlineotp.ui.AndroidAppearanceSettings.flow(this, settings!!) {
                    isOwned() && overviewSessionReady()
                },
                onSaved = { closeHost(); publishSettingsOverview() }, onDismiss = closeHost,
                strings = com.fairuniversal.offlineotp.ui.AndroidAppearanceStrings.of(this))
        }
    }

    /** The About row: the vault screen owns the About overlay, so this page asks it to open. */
    private fun openAboutPage() {
        if (!overviewSessionReady()) return
        setResult(RESULT_OK, Intent().putExtra(Constants.EXTRA_SETTINGS_OPEN_ABOUT, true))
        finish()
    }

    /** The password-change row: the rekey dialog is the vault screen's, so this page asks for it. */
    private fun openPasswordChangePage() {
        if (!overviewSessionReady()) return
        setResult(RESULT_OK, Intent().putExtra(Constants.EXTRA_SETTINGS_OPEN_PASSWORD_CHANGE, true))
        finish()
    }

    /** The hide-issuer row: the stored flag is this build's own, so the page flips it and restates the facts. */
    private fun toggleSharedHideIssuer() {
        val s = settings
        if (s == null || !overviewSessionReady()) return
        s.setBoolean(R.string.settings_key_hide_issuer, !s.isHideIssuerEnabled())
        publishSettingsOverview()
    }

    // Only suppress synchronous native listener recreation while common save completion is pending.
    private var appearanceWriteInProgress = false

    /** Entries at the time the page opened; the page states facts, it does not query the vault. */
    private var entryCount: Int = 0

    private fun vaultFolderPath(): String =
        java.io.File(getFilesDir(), Constants.FILENAME_DATABASE).parent ?: getFilesDir().absolutePath

    private fun showSharedChoiceSettings(kind: com.fairuniversal.offlineotp.ui.portable.ChoiceSettingsKind) {
        if (!overviewSessionReady() ||
            !com.fairuniversal.offlineotp.ui.AndroidChoiceSettings.enabled(this, settings!!, kind)) return
        showTrackedSettingsPrompt { closeHost, isOwned ->
            com.fairuniversal.offlineotp.ui.host.ChoiceSettingsComposeView(this,
                flow = com.fairuniversal.offlineotp.ui.AndroidChoiceSettings.flow(this, settings!!, kind,
                    isAuthorized = { isOwned() && overviewSessionReady() },
                    appearanceWrite = { write ->
                        appearanceWriteInProgress = true
                        try { write() } finally { appearanceWriteInProgress = false }
                    }),
                onSaved = { recreateWindow ->
                    closeHost()
                    if (recreateWindow) recreate() else publishSettingsOverview()
                }, onDismiss = closeHost)
        }
    }

    private fun showSharedBooleanSettings(kind: com.fairuniversal.offlineotp.ui.portable.BooleanSettingsKind) {
        if (!overviewSessionReady()) return
        showTrackedSettingsPrompt { closeHost, isOwned ->
            com.fairuniversal.offlineotp.ui.host.BooleanSettingsComposeView(this,
                flow = com.fairuniversal.offlineotp.ui.AndroidBooleanSettings.flow(this, settings!!, kind) {
                    isOwned() && overviewSessionReady()
                },
                onSaved = { effects ->
                    closeHost()
                    if (effects.refreshScreenPrivacy) applyScreenshotPolicyForForeground()
                    publishSettingsOverview()
                }, onDismiss = closeHost)
        }
    }

    private fun showSharedSearchFields() {
        if (!overviewSessionReady()) return
        showTrackedSettingsPrompt { closeHost, isOwned ->
            com.fairuniversal.offlineotp.ui.host.SearchFieldsComposeView(this,
                flow = com.fairuniversal.offlineotp.ui.AndroidSearchFields.flow(this, settings!!) {
                    isOwned() && overviewSessionReady()
                },
                onSaved = { closeHost(); publishSettingsOverview() },
                onDismiss = closeHost)
        }
    }

    private fun launchRequestedVaultTool() {
        val request = getIntent() ?: return
        val generation = request.getStringExtra(Constants.EXTRA_VAULT_TOOL_GENERATION)?.toLongOrNull() ?: return
        if (!VaultSession.isCurrent(generation) || VaultSession.getKey() !== encryptionKey ||
            encryptionKey == null || isFinishing()) return
        when (request.getIntExtra(Constants.EXTRA_VAULT_TOOL_ACTION, -1)) {
            Constants.INTENT_SETTINGS_PREFERENCES_EXPORT -> confirmPreferencesExport()
            Constants.INTENT_SETTINGS_PREFERENCES_IMPORT -> requestPreferencesImport()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        saveImportFeedback(outState)

        outState.putInt(STATE_ENTRY_COUNT, entryCount)
        outState.putBoolean(STATE_SETTINGS_PICKER, overviewPickerPending)
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (dismissComposeDialogOnBack()) return
        super.onBackPressed()
    }

    override fun onSharedPreferenceChanged(prefs: SharedPreferences?, key: String?) {
        if (isFinishing() || key == null) return
        if (appearanceWriteInProgress && com.fairuniversal.offlineotp.ui.AndroidChoiceSettings.isAppearanceKey(this, key)) return

        // Both switches decide one flag, so either change re-applies the policy for this window.
        if (key == getString(R.string.settings_key_enable_screenshot) ||
                key == getString(R.string.settings_key_hide_in_app_switcher)) {
            applyScreenshotPolicyForForeground()
        }

        if (key == com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_THEME ||
                key == com.fairuniversal.offlineotp.Utilities.PreferencesExport.UI_THEME_BLACK_AUTO ||
                key == getString(R.string.settings_key_lang) ||
                key == getString(R.string.settings_key_backup_location)) {
            recreate()
        }

        publishSettingsOverview()
    }

    override fun requiresVaultSession(): Boolean = true

    override fun onVaultLocked() {
        importFeedback = null
        clearPreferencesExport()
        clearSettingsFeedback()
        settingsOverview?.clear()
        dismissSettingsPrompts()
        encryptionKey = null
        finish()
    }

    private fun launchSettingsDocumentPicker(intent: Intent, requestCode: Int) {
        overviewPickerPending = true
        publishSettingsOverview()
        try {
            startActivityForResult(intent, requestCode)
        } catch (error: RuntimeException) {
            overviewPickerPending = false
            publishSettingsOverview()
            throw error
        }
    }

    /** Asks for a folder (Storage Access Framework) to store the backups in. */
    private fun requestBackupAccess() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION)

        if (settings!!.isBackupLocationSet())
            intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, settings!!.getBackupLocation())

        try {
            launchSettingsDocumentPicker(intent, Constants.INTENT_SETTINGS_BACKUP_LOCATION)
        } catch (error: ActivityNotFoundException) {
            // Work profiles and minimal ROMs may not have a document-tree provider. Do not let
            // this optional backup-location setting crash the entire Settings screen.
            showSettingsFeedback(R.string.backup_toast_file_selection_failed)
        } catch (error: SecurityException) {
            showSettingsFeedback(R.string.backup_toast_location_access_failed)
        }
    }

    /** Shows the read-only private vault directory and managed filenames through the shared Compose dialog. */
    fun showStorageLocation() {
        showTrackedSettingsPrompt { closeHost, isOwned ->
            StorageLocationComposeView(
                activity = this,
                directory = getFilesDir().absolutePath,
                filenames = listOf(
                    Constants.FILENAME_DATABASE,
                    Constants.FILENAME_DATABASE_BACKUP
                ),
                title = getString(R.string.settings_title_storage_location),
                onDismiss = closeHost,
                strings = AndroidStorageLocationStrings.of(this)
            )
        }
    }

    private val preferencesExportFlow by lazy {
        com.fairuniversal.offlineotp.ui.AndroidPreferencesExportFlow.flow(this) { overviewSessionReady() }
    }

    private fun clearPreferencesExport() { preferencesExportFlow.clear() }

    private fun publishPreferencesExportCompletion(completion: com.fairuniversal.offlineotp.ui.portable.PreferencesExportCompletion?) {
        if (completion == null) return
        showSettingsFeedback(when (completion.feedback) {
            com.fairuniversal.offlineotp.ui.portable.PreferencesExportFeedback.FAILED -> getString(R.string.preferences_export_failed)
            com.fairuniversal.offlineotp.ui.portable.PreferencesExportFeedback.SAVED_WITH_SECRETS -> getString(R.string.preferences_export_success_with_secrets)
            com.fairuniversal.offlineotp.ui.portable.PreferencesExportFeedback.SAVED -> getString(R.string.preferences_export_success, completion.keysWritten)
        })
    }

    /** Asks whether the file should carry the backup password, then opens the picker. */
    fun confirmPreferencesExport() {
        if (!overviewSessionReady()) return
        showTrackedSettingsPrompt { closeHost, isOwned ->
            PreferencesExportComposeView(activity = this,
                disclosure = com.fairuniversal.offlineotp.ui.AndroidPreferencesExportDisclosure.disclosure(this) {
                    isOwned() && overviewSessionReady()
                }, onConfirm = { includeSecrets -> closeHost(); startPreferencesExport(includeSecrets = includeSecrets) },
                onDismiss = closeHost, exportStrings = AndroidPreferencesExportStrings.of(this),
                strings = AndroidSharedProgressStrings.of(this))
        }
    }

    private fun startPreferencesExport(includeSecrets: Boolean) {
        if (!preferencesExportFlow.prepare(includeSecrets)) {
            publishPreferencesExportCompletion(preferencesExportFlow.completion)
            return
        }
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/json").putExtra(Intent.EXTRA_TITLE, ExportFileNames.PREFERENCES)
        try {
            launchSettingsDocumentPicker(intent, Constants.INTENT_SETTINGS_PREFERENCES_EXPORT)
        } catch (_: RuntimeException) {
            preferencesExportFlow.clear()
            publishPreferencesExportCompletion(com.fairuniversal.offlineotp.ui.portable.PreferencesExportCompletion(
                com.fairuniversal.offlineotp.ui.portable.PreferencesExportFeedback.FAILED))
        }
    }

    private fun savePreferencesExport(uri: Uri) {
        publishPreferencesExportCompletion(preferencesExportFlow.save(uri.toString()))
    }

    /** Opens the picker; the confirmation happens once the file is known to be readable. */
    fun requestPreferencesImport() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
        try {
            launchSettingsDocumentPicker(intent, Constants.INTENT_SETTINGS_PREFERENCES_IMPORT)
        } catch (_: RuntimeException) {
            showSettingsFeedback(R.string.preferences_import_failed)
        }
    }

    private fun confirmPreferencesImport(uri: Uri) {
        if (!overviewSessionReady()) return
        val bytes = try {
            getContentResolver().openInputStream(uri).use { BoundedInputReader.read(it, PreferencesExport.MAX_BYTES) }
        } catch (_: RuntimeException) {
            showSettingsFeedback(R.string.preferences_import_failed)
            return
        }
        var ownsHost: () -> Boolean = { true }
        val flow = com.fairuniversal.offlineotp.ui.AndroidPreferencesImportFlow.flow(this, bytes) {
            ownsHost() && overviewSessionReady()
        }
        if (!flow.readPreview()) {
            flow.failure?.let {
                showSettingsFeedback(if (it == com.fairuniversal.offlineotp.ui.portable.PreferencesImportFailure.WRONG_PLATFORM)
                    R.string.preferences_import_wrong_platform else R.string.preferences_import_failed)
            }
            return
        }
        showTrackedSettingsPrompt { closeHost, isOwned ->
            ownsHost = isOwned
            com.fairuniversal.offlineotp.ui.host.PreferencesImportFlowComposeView(this, flow,
                detail = getString(R.string.preferences_import_question_detail), strings = AndroidPreferencesImportStrings.of(this),
                onApplied = { result ->
                    closeHost()
                    importFeedback = PreferencesImportFeedback(overviewGeneration, result.applied, result.skipped, result.includesSecrets)
                    if (!isFinishing()) recreate()
                }, onDismiss = closeHost)
        }
    }

    private fun completeSettingsDocumentPicker(requestCode: Int) {
        if (requestCode in listOf(Constants.INTENT_SETTINGS_BACKUP_LOCATION,
                Constants.INTENT_SETTINGS_PREFERENCES_EXPORT, Constants.INTENT_SETTINGS_PREFERENCES_IMPORT)) {
            overviewPickerPending = false
            publishSettingsOverview()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        completeSettingsDocumentPicker(requestCode)

        if (requestCode == Constants.INTENT_SETTINGS_PREFERENCES_EXPORT) {
            if (resultCode == RESULT_OK && data?.data != null) savePreferencesExport(data.data!!)
            else { clearPreferencesExport() }
        } else if (requestCode == Constants.INTENT_SETTINGS_PREFERENCES_IMPORT) {
            if (resultCode == RESULT_OK && data?.data != null) confirmPreferencesImport(data.data!!)
        } else if (requestCode == Constants.INTENT_SETTINGS_BACKUP_LOCATION && resultCode == RESULT_OK) {
            val treeUri: Uri? = data?.data
            if (treeUri != null && "content" == treeUri.getScheme() &&
                    treeUri.toString().length <= InputPolicy.MAX_URI_CHARS) {
                try {
                    val takeFlags = data.getFlags() and
                            (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                    getContentResolver().takePersistableUriPermission(treeUri, takeFlags)
                    settings!!.setBackupLocation(treeUri)
                } catch (error: RuntimeException) {
                    showSettingsFeedback(R.string.backup_toast_location_access_failed)
                }
            }
        }
    }

    override fun onDestroy() {
        clearPreferencesExport()
        clearSettingsFeedback()
        settingsOverview?.clear()
        settingsOverview = null
        dismissSettingsPrompts()
        settingsModalNavigation.close()
        prefs?.unregisterOnSharedPreferenceChangeListener(this)
        encryptionKey = null
        prefs = null

        super.onDestroy()
    }

}
