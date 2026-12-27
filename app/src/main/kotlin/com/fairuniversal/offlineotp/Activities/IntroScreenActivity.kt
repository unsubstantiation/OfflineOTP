package com.fairuniversal.offlineotp.Activities

import android.content.Intent
import android.net.Uri
import android.os.Bundle

import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.AndroidSharedSetupStrings
import com.fairuniversal.offlineotp.ui.AndroidSetupWizardStrings
import com.fairuniversal.offlineotp.ui.AndroidBackupDialogStrings
import com.fairuniversal.offlineotp.Tasks.FinishIntroTask
import com.fairuniversal.offlineotp.Tasks.FirstRunBackupRestoreTask
import com.fairuniversal.offlineotp.Tasks.TaskOutcome
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.Tools
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.ui.host.EncryptedRestorePasswordComposeView
import com.fairuniversal.offlineotp.ui.host.SetupWizardComposeView

import java.util.Arrays

/**
 * First-run wizard.
 *
 * The two steps — welcome-and-password, create-or-restore — are the shared wizard
 * (`ui-foundation`'s `SharedSetupWizardScreen`); [SetupWizardComposeView] is the platform lifetime
 * around it, and this activity is the platform half: it supplies the translation, and it owns what
 * the wizard must not. This activity owns everything the wizard must not: the storage and settings
 * contract ([FinishIntroTask]), the first-run backup picker and its password prompt, the derived
 * key handoff to [VaultSession], and the result contract with [MainActivity].
 *
 * Credentials never reach a saved instance state: the wizard holds the typed password only in
 * composition memory and drops it as soon as setup takes ownership.
 */
open class IntroScreenActivity : ThemedActivity() {
    private val passwordEnrollment = com.fairuniversal.offlineotp.Utilities.PasswordBiometricEnrollment(this)
    private var wizardView: SetupWizardComposeView? = null
    private var setupFinished = false
    private var encryptionKey: ByteArray? = null
    private var setupGeneration: Long = VaultSession.generation()
    private var activeTask: FinishIntroTask? = null
    private var firstRunRestoreTask: FirstRunBackupRestoreTask? = null
    private var firstRunPasswordDialog: EncryptedRestorePasswordComposeView? = null

    private companion object {
        const val REQUEST_FIRST_RUN_BACKUP = 6419

        /** Saved-state key for the setup outcome; never carries key material. */
        const val STATE_SETUP_FINISHED = "intro_setup_finished"
        const val STATE_SETUP_GENERATION = "intro_setup_generation"
    }

    /** Publishes the provisioning state to the wizard's navigation chrome. */
    private fun publishSetupNavigation() {
        wizardView?.render(navigationBusy(), setupFinished)
    }

    private fun navigationBusy(): Boolean =
        activeTask != null || firstRunRestoreTask != null || firstRunPasswordDialog != null || passwordEnrollment.pending

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // The wizard is not portrait-locked any more, so it can be recreated at any step.
        // A completed setup must stay completed: the settings and vault are already committed.
        setupFinished = savedInstanceState?.getBoolean(STATE_SETUP_FINISHED, false) == true
        if (savedInstanceState != null) {
            setupGeneration = savedInstanceState.getLong(STATE_SETUP_GENERATION, setupGeneration)
        }

        // The wizard does not extend BaseActivity, so the screenshot policy has to be applied here.
        Tools.applyScreenshotPolicy(getWindow(), Settings(this).getScreenshotsEnabled())

        val wizardStrings = AndroidSetupWizardStrings.of(this).let { strings ->
            if (isDeviceRooted()) strings else strings.copy(rootWarning = "")
        }
        val wizard = SetupWizardComposeView(
            this,
            wizardStrings,
            AndroidSharedSetupStrings.of(this),
            validate = { password, confirmation -> validateCredentials(password, confirmation) },
            onFinish = { finishSetup() },
            onCreateVault = { password -> createVault(password) },
            onRestore = { chooseFirstRunBackup() },
            enrollmentLabel = getString(R.string.biometric_enable_checkbox),
            canEnroll = com.fairuniversal.offlineotp.Utilities.BiometricKeyStore.availability(this).isAvailable,
            language = com.fairuniversal.offlineotp.ui.unlock.SharedLanguageSelection(
                selected = storedLanguage(), onChoose = { value -> chooseFirstRunLanguage(value) })
        )
        wizardView = wizard
        if (setupFinished) wizard.render(navigationBusy(), true)
        setContentView(wizard)
        publishSetupNavigation()
    }

    /**
     * The language the first-run row starts from: the stored `pref_lang`, never a list of its own.
     *
     * `system` when nothing was ever chosen, which is also what an unknown hand-edited value
     * degrades to — the row then shows the system default, the same row the settings dialog marks.
     */
    private fun storedLanguage(): String =
        com.fairuniversal.offlineotp.ui.AndroidSettingsFlows
            .readText(this, settings ?: Settings(this), com.fairuniversal.offlineotp.ui.portable.StoredSetting.LANGUAGE)
            ?: com.fairuniversal.offlineotp.ui.portable.PortableLocale.SYSTEM

    /**
     * The first-run language choice, saved exactly where the settings page saves it.
     *
     * The wizard's wording is resolved from `R.string` through the activity's localized context, so
     * a new language means a new context: the activity recreates itself, as it does when the same
     * choice is saved while the vault is open. Nothing is provisioned yet at this point, so the
     * restart costs the typed password and nothing else.
     */
    private fun chooseFirstRunLanguage(value: String) {
        val store = settings ?: Settings(this)
        if (navigationBusy() || isFinishing() || value == storedLanguage()) return
        store.setLocale(value)
        recreate()
    }

    public override fun onResume() {
        super.onResume()
        Tools.applyScreenshotPolicy(getWindow(), Settings(this).getScreenshotsEnabled())
    }

    public override fun onPause() {
        // Same app switcher rule as BaseActivity: shown unless the user hid the preview.
        val settings = Settings(this)
        Tools.applyAppSwitcherPolicy(getWindow(),
            settings.getScreenshotsEnabled(), settings.getHideInAppSwitcher())
        super.onPause()
    }

    /**
     * The credential gate for the wizard's password step.
     *
     * A new vault always needs a portable password: it is the only method the wizard offers, and
     * `FinishIntroTask` rejects any other combination a second time.
     */
    private fun validateCredentials(password: String, confirmation: String): String? {
        return when (com.fairuniversal.offlineotp.ui.portable.SetupCredentialPolicy.problem(password, confirmation)) {
            com.fairuniversal.offlineotp.ui.portable.SetupCredentialProblem.EMPTY -> getString(R.string.intro_slide3_warn_no_password)
            com.fairuniversal.offlineotp.ui.portable.SetupCredentialProblem.BROKEN_CHARACTER -> getString(R.string.intro_password_invalid_characters)
            com.fairuniversal.offlineotp.ui.portable.SetupCredentialProblem.TOO_SHORT -> getString(R.string.settings_label_short_password,
                com.fairuniversal.offlineotp.ui.portable.PortableInputBounds.MIN_PASSWORD_CHARS)
            com.fairuniversal.offlineotp.ui.portable.SetupCredentialProblem.TOO_LONG -> getString(R.string.intro_slide3_warn_max_password,
                com.fairuniversal.offlineotp.ui.portable.PortableInputBounds.MAX_TEXT_CHARS)
            com.fairuniversal.offlineotp.ui.portable.SetupCredentialProblem.CONFIRMATION_EMPTY -> getString(R.string.intro_slide3_warn_confirm_password)
            com.fairuniversal.offlineotp.ui.portable.SetupCredentialProblem.MISMATCH -> getString(R.string.intro_slide3_warn_password_mismatch)
            null -> null
        }
    }

    /**
     * A heuristic for the rooted-device notice in initial setup. Advisory only: it never blocks
     * setup and is not a security boundary. It never runs another program (no `su`), only reads
     * build tags and checks well-known file paths; an app that can see them is, by definition,
     * already inside the environment it is warning about.
     */
    private fun isDeviceRooted(): Boolean {
        if (android.os.Build.TAGS?.contains("test-keys") == true) return true
        val markers = listOf(
            "/system/bin/su", "/system/xbin/su", "/sbin/su", "/system/xbin/daemonsu",
            "/su/bin/su", "/system/app/Superuser.apk"
        )
        return markers.any { java.io.File(it).exists() }
    }

    /** Creates the first vault from the wizard's selection, optionally seeded from a restore. */
    internal fun createInitialVaultFromSetup(entries: ArrayList<com.fairuniversal.offlineotp.Database.Entry>? = null) {
        val wizard = wizardView ?: return
        val password = wizard.passwordSnapshot()
        wizard.clearCredentials()
        provisionVault(password, entries)
    }

    /** Creates the first vault from the wizard's completion step. */
    private fun createVault(password: String) {
        provisionVault(password, null)
    }

    internal fun chooseFirstRunBackup() {
        if (firstRunRestoreTask != null) return
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            setType("application/octet-stream")
        }
        showRestoreProgress()
        try { startActivityForResult(intent, REQUEST_FIRST_RUN_BACKUP) }
        catch (_: Exception) { showRestoreError(getString(R.string.intro_restore_picker_failed)) }
    }

    @Deprecated("The setup wizard still uses the Android document picker contract")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_FIRST_RUN_BACKUP) return
        if (resultCode != RESULT_OK || data?.data == null) {
            showRestoreError(getString(R.string.intro_restore_cancelled_choose))
            return
        }
        promptFirstRunBackupPassword(data.data!!)
    }

    private fun showRestoreProgress() {
        wizardView?.renderRestore(true, "")
        publishSetupNavigation()
    }

    private fun showRestoreError(text: String) {
        wizardView?.renderRestore(false, text)
        publishSetupNavigation()
    }

    /**
     * Asks for the backup password before the first vault exists.
     *
     * The guard is this activity's own lifetime, never the vault session's generation: there is no
     * session yet, and the file picker stops the process, so a `relock-on-background` lock advances
     * the generation while the user is choosing a file. Gating on `VaultSession.isCurrent` therefore
     * discarded the password the user had just typed and the "Open backup" press did nothing at all.
     * A late callback from a destroyed activity is what this identity check is for.
     */
    private fun promptFirstRunBackupPassword(uri: Uri) {
        firstRunPasswordDialog?.dismiss()
        lateinit var view: EncryptedRestorePasswordComposeView
        view = EncryptedRestorePasswordComposeView(
            activity = this,
            decodeDescription = getString(R.string.compose_backup_intro_password_hint),
            strings = AndroidBackupDialogStrings.of(this),
            onDecode = { password ->
                if (firstRunPasswordDialog === view && !isFinishing() && !isDestroyed()) {
                    firstRunPasswordDialog = null
                    view.dismiss()
                    readFirstRunBackup(uri, password)
                }
            },
            onDecodeSelected = { password, format ->
                if (firstRunPasswordDialog === view && !isFinishing() && !isDestroyed()) {
                    firstRunPasswordDialog = null; view.dismiss()
                    readFirstRunBackup(uri, password, format)
                }
            },
            onDismiss = {
                if (firstRunPasswordDialog === view) {
                    firstRunPasswordDialog = null
                    showRestoreError(getString(R.string.intro_restore_cancelled_unchanged))
                }
                view.dismiss()
            }
        )
        firstRunPasswordDialog = view
        view.show()
    }

    private fun readFirstRunBackup(uri: Uri, backupPassword: String, format: String? = null) {
        val task = FirstRunBackupRestoreTask(this, uri, backupPassword, format)
        firstRunRestoreTask = task
        showRestoreProgress()
        task.setOutcomeCallback { outcome ->
            if (firstRunRestoreTask !== task) {
                task.disposeOutcome(outcome)
                return@setOutcomeCallback
            }
            firstRunRestoreTask = null
            if (outcome is TaskOutcome.Value) {
                val entries = outcome.value.entries
                outcome.value.entries = null // Transfer ownership to setup; disposal must not wipe it.
                // Only a failed decryption is the password's fault. A file that could not be read, or
                // is not a backup this app reads, says so instead of asking for the password again.
                if (entries == null) showRestoreError(getString(
                    if (outcome.value.reason == FirstRunBackupRestoreTask.Reason.PASSWORD)
                        R.string.intro_restore_password_failed else R.string.intro_restore_failed))
                else createInitialVaultFromSetup(entries)
                task.disposeOutcome(outcome)
            } else {
                task.disposeOutcome(outcome)
                showRestoreError(getString(R.string.intro_restore_failed))
            }
        }
        task.execute()
    }

    /**
     * Runs the setup task for the wizard's selection.
     *
     * A missing password fails before any task runs: the wizard must not start provisioning it
     * cannot satisfy.
     */
    private fun provisionVault(password: String?, initialEntries: ArrayList<com.fairuniversal.offlineotp.Database.Entry>?) {
        if (password.isNullOrEmpty()) {
            initialEntries?.forEach { it.destroy() }; initialEntries?.clear()
            setupFinished = false
            showRestoreError(getString(R.string.intro_slide4_desc_failed))
            return
        }

        val task = FinishIntroTask(this, password, initialEntries)
        activeTask?.let {
            it.setOutcomeCallback(null)
            it.cancel()
        }
        activeTask = task
        task.setOutcomeCallback { outcome ->
            if (activeTask !== task) {
                task.disposeOutcome(outcome)
                return@setOutcomeCallback
            }
            activeTask = null
            if (outcome is TaskOutcome.Value) {
                try {
                    handleTaskResult(outcome.value)
                } finally {
                    task.disposeOutcome(outcome)
                }
            } else {
                setupFinished = false
                showRestoreError(getString(R.string.intro_slide4_desc_failed))
            }
            publishSetupNavigation()
        }

        showRestoreProgress()
        task.execute()
    }

    private fun handleTaskResult(result: FinishIntroTask.Result) {
        if (!VaultSession.isCurrent(result.generation)) {
            result.encryptionKey?.let { Arrays.fill(it, 0) }
            return
        }
        setupFinished = result.saveSuccessful
        // Setup commits under whatever generation is current: the wizard outlives a background
        // relock, so the handoff must carry the generation the vault was actually committed under.
        setupGeneration = result.generation
        if (result.saveSuccessful) {
            // Publish the one-use, generation-bound handoff as soon as the vault is committed: a
            // rotation between here and onSendActivityResult must not lose the only copy of the key.
            result.encryptionKey?.let { VaultSession.offerDerivedKey(it.copyOf(), result.generation) }
            encryptionKey?.let { Arrays.fill(it, 0) }
            encryptionKey = result.encryptionKey?.copyOf()
            wizardView?.renderRestore(false, "")
        } else {
            wizardView?.renderRestore(false, getString(R.string.intro_slide4_desc_failed))
        }
    }

    /** Hands the finished (or abandoned) wizard back to [MainActivity]. */
    internal fun finishSetup() {
        if (!setupFinished || passwordEnrollment.pending) return
        val key = encryptionKey
        if (wizardView?.enableBiometrics == true && key != null && VaultSession.isCurrent(setupGeneration)) {
            passwordEnrollment.start(key.copyOf(), setupGeneration) { accepted ->
                if (accepted != null) completeSetup()
                else publishSetupNavigation()
            }
            publishSetupNavigation()
        } else completeSetup()
    }

    private fun completeSetup() {
        setResult(RESULT_OK, onSendActivityResult(RESULT_OK))
        finish()
    }

    /** Returns the setup result to MainActivity and hands any derived key to [VaultSession]. */
    internal fun onSendActivityResult(result: Int): Intent {
        val data = Intent()
        if (setupFinished) passwordEnrollment.appendNotice(data)
        data.putExtra(Constants.EXTRA_INTRO_FINISHED, setupFinished)
        val key = encryptionKey
        if (key != null) {
            VaultSession.offerDerivedKey(key, setupGeneration)
            Arrays.fill(key, 0)
            encryptionKey = null
        }

        return data
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // Only the outcome is saved: the derived key and the credentials never enter a Bundle.
        outState.putBoolean(STATE_SETUP_FINISHED, setupFinished)
        outState.putLong(STATE_SETUP_GENERATION, setupGeneration)
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        // A dialog on top takes the press; the screen itself still refuses to be left.
        if (dismissComposeDialogOnBack()) return
        // Prevent leaving the intro screen before initial setup completes.
    }

    override fun onStop() {
        passwordEnrollment.cancel()
        super.onStop()
    }

    override fun onDestroy() {
        passwordEnrollment.cancel()
        wizardView?.close(); wizardView = null
        firstRunPasswordDialog?.dismiss()
        firstRunPasswordDialog = null
        firstRunRestoreTask?.let { it.setOutcomeCallback(null); it.cancel() }
        firstRunRestoreTask = null
        activeTask?.let { it.setOutcomeCallback(null); it.cancel() }
        activeTask = null
        encryptionKey?.let { Arrays.fill(it, 0) }
        encryptionKey = null
        super.onDestroy()
    }
}
