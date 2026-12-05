package com.fairuniversal.offlineotp.Activities

import android.app.KeyguardManager
import android.content.Context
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
import com.fairuniversal.offlineotp.Utilities.InputPolicy
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.Tools
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.ui.host.EncryptedRestorePasswordComposeView
import com.fairuniversal.offlineotp.ui.host.SetupWizardComposeView

import java.util.Arrays

/**
 * First-run wizard.
 *
 * The five steps — welcome, encryption, credentials, Android backup, create-or-restore — are
 * rendered by the shared Compose wizard ([SetupWizardComposeView]), the same shared surfaces the
 * desktop build uses. This activity owns everything the wizard must not: the storage and settings
 * contract ([FinishIntroTask]), the first-run backup picker and its password prompt, the derived
 * key handoff to [VaultSession], and the result contract with [MainActivity].
 *
 * Credentials never reach a saved instance state: the wizard holds the typed password only in
 * composition memory and drops it as soon as setup takes ownership.
 */
open class IntroScreenActivity : ThemedActivity() {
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
        activeTask != null || firstRunRestoreTask != null || firstRunPasswordDialog != null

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

        val wizard = SetupWizardComposeView(
            this,
            AndroidSetupWizardStrings.of(this),
            AndroidSharedSetupStrings.of(this),
            getString(R.string.button_back),
            getString(R.string.button_next),
            validate = { choice, password, confirmation -> validateCredentials(choice, password, confirmation) },
            onFinish = { finishSetup() },
            onCreateVault = { choice, password, syncEnabled -> createVault(authMethodOf(choice), password, syncEnabled) },
            onRestore = { chooseFirstRunBackup() }
        )
        wizardView = wizard
        if (setupFinished) wizard.render(navigationBusy(), true)
        setContentView(wizard)
        publishSetupNavigation()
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

    /** Maps the credential choice index to the stored method; unknown indexes fall back to password. */
    private fun authMethodOf(choice: Int): Constants.AuthMethod =
        Constants.AuthMethod.values().getOrNull(choice) ?: Constants.AuthMethod.PASSWORD

    /**
     * Credential gate for the wizard's credentials step.
     *
     * A new vault always needs a portable password: biometrics and device credentials can be added
     * after setup, and `FinishIntroTask` rejects any other combination a second time.
     */
    private fun validateCredentials(choice: Int, password: String, confirmation: String): String? {
        val method = authMethodOf(choice)
        if (method != Constants.AuthMethod.PASSWORD) return getString(R.string.intro_slide3_warn_no_password)
        if (password.isEmpty()) return getString(R.string.intro_slide3_warn_no_password)
        if (password.length < Constants.AUTH_MIN_PASSWORD_LENGTH)
            return getString(R.string.settings_label_short_password, Constants.AUTH_MIN_PASSWORD_LENGTH)
        if (password.length > InputPolicy.MAX_TEXT_CHARS)
            return getString(R.string.intro_slide3_warn_max_password, InputPolicy.MAX_TEXT_CHARS)
        if (confirmation.isEmpty()) return getString(R.string.intro_slide3_warn_confirm_password)
        if (confirmation != password) return getString(R.string.intro_slide3_warn_password_mismatch)
        if (method == Constants.AuthMethod.DEVICE) {
            val manager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager?
            if (manager == null || !manager.isKeyguardSecure())
                return getString(R.string.settings_toast_auth_device_not_secure)
        }
        return null
    }

    /** Creates the first vault from the wizard's selection, optionally seeded from a restore. */
    internal fun createInitialVaultFromSetup(entries: ArrayList<com.fairuniversal.offlineotp.Database.Entry>? = null) {
        val wizard = wizardView ?: return
        val method = authMethodOf(wizard.authSelection())
        val password = wizard.passwordSnapshot()
        val syncEnabled = wizard.syncSnapshot()
        wizard.clearCredentials()
        saveSettings(Constants.EncryptionType.PASSWORD, method, password, syncEnabled, entries)
    }

    /** Creates the first vault from the wizard's completion step. */
    private fun createVault(authMethod: Constants.AuthMethod, password: String, syncEnabled: Boolean) {
        saveSettings(Constants.EncryptionType.PASSWORD, authMethod, password, syncEnabled, null)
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

    private fun promptFirstRunBackupPassword(uri: Uri) {
        firstRunPasswordDialog?.dismiss()
        lateinit var view: EncryptedRestorePasswordComposeView
        view = EncryptedRestorePasswordComposeView(
            activity = this,
            decodeDescription = getString(R.string.compose_backup_intro_password_hint),
            strings = AndroidBackupDialogStrings.of(this),
            onDecode = { password ->
                if (firstRunPasswordDialog === view && !isFinishing() && VaultSession.isCurrent(setupGeneration)) {
                    firstRunPasswordDialog = null
                    view.dismiss()
                    readFirstRunBackup(uri, password)
                }
            },
            onDecodeSelected = { password, format, variant ->
                if (firstRunPasswordDialog === view && !isFinishing() && VaultSession.isCurrent(setupGeneration)) {
                    firstRunPasswordDialog = null; view.dismiss()
                    readFirstRunBackup(uri, password, format, variant)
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

    private fun readFirstRunBackup(uri: Uri, backupPassword: String, format: String? = null, variant: String = "encrypted") {
        val task = FirstRunBackupRestoreTask(this, uri, backupPassword, format, variant)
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
                if (entries == null) showRestoreError(getString(R.string.intro_restore_password_failed))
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
    private fun saveSettings(encryptionType: Constants.EncryptionType, authMethod: Constants.AuthMethod,
                             password: String?, androidSyncEnabled: Boolean,
                             initialEntries: ArrayList<com.fairuniversal.offlineotp.Database.Entry>? = null) {
        if (authMethod == Constants.AuthMethod.PASSWORD && (password == null || password.isEmpty())) {
            initialEntries?.forEach { it.destroy() }; initialEntries?.clear()
            setupFinished = false
            showRestoreError(getString(R.string.intro_slide4_desc_failed))
            return
        }

        val task = FinishIntroTask(this, encryptionType, authMethod, password, androidSyncEnabled, initialEntries)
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
        if (!setupFinished) return
        setResult(RESULT_OK, onSendActivityResult(RESULT_OK))
        finish()
    }

    /** Returns the setup result to MainActivity and hands any derived key to [VaultSession]. */
    internal fun onSendActivityResult(result: Int): Intent {
        val data = Intent()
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
        // Prevent leaving the intro screen before initial setup completes.
    }

    override fun onDestroy() {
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
