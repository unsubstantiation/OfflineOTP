package com.fairuniversal.offlineotp.Activities

import com.fairuniversal.offlineotp.domain.UnlockAttemptPolicy
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager.LayoutParams



import com.fairuniversal.offlineotp.ui.host.AuthenticationComposeView
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Tasks.AuthenticationError
import com.fairuniversal.offlineotp.Tasks.AuthenticationOutcome
import com.fairuniversal.offlineotp.Tasks.AuthenticationTask
import com.fairuniversal.offlineotp.Tasks.TaskFailure
import com.fairuniversal.offlineotp.ui.portable.UnlockFailureKind
import com.fairuniversal.offlineotp.ui.portable.UnlockRetryPolicy
import com.fairuniversal.offlineotp.Utilities.BiometricKeyStore
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.CrashGuard
import com.fairuniversal.offlineotp.Utilities.Constants.AuthMethod
import com.fairuniversal.offlineotp.Utilities.HardwareUnlockStore
import com.fairuniversal.offlineotp.Utilities.VaultSession

import java.util.Arrays

/** Prompts for the password or PIN and hands the derived key to [VaultSession]. */
open class AuthenticateActivity : BackgroundTaskActivity<AuthenticationOutcome>() {

    private var sharedAuthentication: AuthenticationComposeView? = null
    private var terminalFailureMessage = 0
    private var authForeground = false
    private val passwordEnrollment = com.fairuniversal.offlineotp.Utilities.PasswordBiometricEnrollment(this)
    private var authTaskRunning = false

    private fun publishAuthentication() {
        sharedAuthentication?.render(authTaskRunning || hardwarePending || biometricPending || passwordEnrollment.pending,
            hardwareAllowed, biometricAllowed, authForeground, settings?.getAutoUnlockAfterAutofill() == true)
    }

    private var authMethod: AuthMethod = AuthMethod.NONE
    private var newEncryption: String? = ""
    private var existingAuthCredentials: String = ""
    private var isAuthUpgrade: Boolean = false

    private var hardwareAllowed = false
    private var hardwarePending = false
    private var hardwareGeneration = -1L
    private var biometricAllowed = false
    private var biometricPending = false
    private var biometricGeneration = -1L
    private var biometricAutoShown = false
    private val biometricAttempt = UnlockAttemptPolicy()
    private var biometricTicket = 0L
    // One rule for a failed attempt, shared with the desktop and the iPhone (`:ui-contract`).
    private val unlockRetry = UnlockRetryPolicy()
    private val hardwareAttempt = UnlockAttemptPolicy()
    private var hardwareTicket = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyScreenshotPolicyForForeground()
        val failure = savedInstanceState?.getInt("terminal_auth_failure", 0) ?: 0
        if (failure == R.string.auth_toast_password_missing || failure == R.string.settings_toast_auth_upgrade_failed) {
            showTerminalFailure(failure)
            return
        }

        authMethod = settings!!.getAuthMethod()
        newEncryption = getIntent()?.getStringExtra(Constants.EXTRA_AUTH_NEW_ENCRYPTION)
        existingAuthCredentials = settings!!.getAuthCredentials()
        val portableVault = com.fairuniversal.offlineotp.Utilities.DatabaseHelper.hasPortableVault(this)
        if (existingAuthCredentials.isEmpty() && !portableVault) {
            existingAuthCredentials = settings!!.getOldCredentials(authMethod)
            isAuthUpgrade = true
        }

        // Abort if no current or legacy credentials are stored.
        if (existingAuthCredentials.isEmpty() && !portableVault) {
            showTerminalFailure(R.string.auth_toast_password_missing)
            return
        }
        // Only password authentication uses this screen.
        if (authMethod != AuthMethod.PASSWORD) {
            finishWithResult(false, null)
            return
        }

        setTitle(R.string.auth_activity_title)
        initSharedAuthentication()

        setBroadcastCallback {
            if (settings!!.getRelockOnScreenOff()) {
                cancelBackgroundTask()
            }
        }

        getWindow().setSoftInputMode(LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)

        // Auto-prompt fingerprint if it is the quick unlock for this vault. A cancel falls back
        // to the password; the vault file is unchanged so the password still works.
        if (shouldOfferBiometric() && !biometricAutoShown) {
            biometricAutoShown = true
            // Let the view inflate before the system prompt appears.
            sharedAuthentication?.postDelayed({ if (!isFinishing() && authForeground) triggerBiometricUnlock() }, 300)
        }
    }

    private fun initSharedAuthentication() {
        initializeQuickUnlockAvailability()
        val labelMsg = getIntent()?.getIntExtra(Constants.EXTRA_AUTH_MESSAGE, R.string.auth_msg_authenticate)
            ?: R.string.auth_msg_authenticate
        val shared = AuthenticationComposeView(this, getString(R.string.auth_activity_title), getString(labelMsg),
            getString(R.string.auth_button_unlock), getString(R.string.compose_unlocking),
            getString(R.string.hardware_unlock_button), getString(R.string.biometric_unlock_button),
            passwordLabel = getString(R.string.auth_hint_password),
            showLabel = getString(R.string.compose_email_show_password), hideLabel = getString(R.string.compose_email_hide_password),
            blockAccessibility = settings!!.getBlockAccessibility(), blockAutofill = settings!!.getBlockAutofill(),
            enrollmentLabel = getString(R.string.biometric_enable_checkbox), canEnroll = canEnrollBiometrics(),
            onUnlock = ::startAuthTask, onAction = { key ->
                if (authForeground && !isFinishing()) {
                    when (key) {
                        "hardware" -> triggerHardwareUnlock()
                        "biometric" -> if (biometricAllowed) { clearPasswordInput(); triggerBiometricUnlock() }
                    }
                    publishAuthentication()
                }
            })
        sharedAuthentication = shared
        setContentView(shared)
        publishAuthentication()
    }

    private fun initializeQuickUnlockAvailability() {
        hardwareAllowed = getIntent()?.getBooleanExtra(Constants.EXTRA_AUTH_ALLOW_HARDWARE, false) == true &&
            newEncryption.isNullOrEmpty() && authMethod == AuthMethod.PASSWORD &&
            settings?.getEncryption() == Constants.EncryptionType.PASSWORD && HardwareUnlockStore.read(this) != null
        biometricAllowed = shouldOfferBiometric()
    }

    private fun triggerHardwareUnlock() {
        if (terminalFailureMessage == 0 && !hardwarePending && !biometricPending && !authTaskRunning && authForeground && hardwareAllowed && !isFinishing()) {
            sharedAuthentication?.clearFeedback()
            clearPasswordInput()
            hardwarePending = true
            hardwareGeneration = VaultSession.generation()
            hardwareTicket = hardwareAttempt.start(hardwareGeneration, authForeground && !isFinishing())
            if (hardwareTicket == 0L) { hardwarePending = false; return }
            startActivityForResult(Intent(this, HardwareUnlockActivity::class.java), Constants.INTENT_AUTH_HARDWARE)
        }
    }

    private fun canEnrollBiometrics(): Boolean = newEncryption.isNullOrEmpty() &&
        authMethod == AuthMethod.PASSWORD && settings?.getEncryption() == Constants.EncryptionType.PASSWORD &&
        !(BiometricKeyStore.isEnabled(this) && BiometricKeyStore.hasStoredKey(this)) &&
        BiometricKeyStore.availability(this).isAvailable

    private fun shouldOfferBiometric(): Boolean {
        if (!newEncryption.isNullOrEmpty()) return false
        if (authMethod != AuthMethod.PASSWORD) return false
        if (settings?.getEncryption() != Constants.EncryptionType.PASSWORD) return false
        if (!BiometricKeyStore.isEnabled(this)) return false
        if (!BiometricKeyStore.hasStoredKey(this)) return false
        return BiometricKeyStore.availability(this).isAvailable
    }

    private fun triggerBiometricUnlock() {
        if (terminalFailureMessage != 0 || biometricPending || hardwarePending || authTaskRunning || !authForeground || isFinishing()) return
        sharedAuthentication?.clearFeedback()
        biometricPending = true
        biometricGeneration = VaultSession.generation()
        val expected = biometricGeneration
        val ticket = biometricAttempt.start(expected, authForeground && !isFinishing())
        if (ticket == 0L) { biometricPending = false; return }
        biometricTicket = ticket
        BiometricKeyStore.load(this) { result ->
            if (!biometricAttempt.current(ticket, VaultSession.generation(), authForeground && !isFinishing())) {
                result.getOrNull()?.fill(0)
                if (biometricTicket == ticket) { biometricAttempt.cancel(); biometricPending = false }
                publishAuthentication()
                return@load
            }
            biometricAttempt.complete(ticket, VaultSession.generation(), authForeground && !isFinishing(), result.isSuccess)
            if (result.isSuccess) {
                val vaultKey = result.getOrNull()
                if (vaultKey != null && vaultKey.isNotEmpty()) {
                    // Hand the vault key to the session; the GCM tag is the real gate, not the
                    // biometric — a key that was re-encrypted after a password change will fail
                    // to open the file and the load path will have already cleared the stale item.
                    //
                    // The prompt is still dismissing itself inside this callback, so finishing the
                    // activity here would tear its window state out from under it and take the
                    // process down right after the unlock. The result travels on the next
                    // main-loop turn instead, once the prompt has gone.
                    deliverBiometricKey(vaultKey, expected)
                } else {
                    try { vaultKey?.fill(0) } catch (_: Exception) { }
                    biometricPending = false
                }
                publishAuthentication()
                return@load
            }
            biometricPending = false
            val error = BiometricKeyStore.errorFromResult(result)
                    ?: BiometricKeyStore.BiometricError.FAILED
            // A shortcut that can no longer be used is removed rather than offered again; a
            // cancel or a lockout keeps the button so the person can simply retry.
            when (error) {
                BiometricKeyStore.BiometricError.MISSING -> {
                    BiometricKeyStore.clear(this)
                    biometricAllowed = false
                }
                BiometricKeyStore.BiometricError.NOT_ENROLLED,
                BiometricKeyStore.BiometricError.UNAVAILABLE -> biometricAllowed = false
                else -> Unit
            }
            // Recoverable biometric status belongs to the shared page, not a native Toast.
            sharedAuthentication?.showFeedback(error.message(this))
            publishAuthentication()
        }
    }

    override fun cancelTaskOnScreenOff(): Boolean {
        return true
    }

    override fun onReturnToCanceledTask() {
        clearPasswordInput()
        sharedAuthentication?.requestCredentialFocus()
    }

    private fun clearPasswordInput() {
        sharedAuthentication?.clearCredential()
    }

    override fun setupUiForTaskState(isTaskRunning: Boolean) {
        authTaskRunning = isTaskRunning
        publishAuthentication()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == Constants.INTENT_AUTH_HARDWARE) {
            val accepted = hardwareAttempt.complete(hardwareTicket, VaultSession.generation(), hardwarePending && !isFinishing(), resultCode == RESULT_OK)
            hardwarePending = false
            if (accepted) finishWithResult(true, null, hardwareGeneration)
            publishAuthentication()
        }
    }

    private fun startAuthTask(plainPassword: String) {
        if (terminalFailureMessage != 0 || !authForeground || authTaskRunning || biometricPending || hardwarePending || passwordEnrollment.pending || isFinishing()) return
        sharedAuthentication?.clearFeedback()
        val task = AuthenticationTask(this, isAuthUpgrade, existingAuthCredentials, plainPassword)
        try {
            startBackgroundTask(task)
        } finally {
            // The task owns its immutable copy; do not leave another copy in the UI widget.
            clearPasswordInput()
        }
    }

    override fun onTaskFailure(error: TaskFailure) {
        // An attempt that could not even be evaluated is retryable: closing the app here turned a
        // slow or interrupted check into an exit instead of another chance to type the password.
        stayForFailure(UnlockFailureKind.INTERNAL, R.string.settings_toast_encryption_auth_failed)
    }

    override fun onTaskResult(result: AuthenticationOutcome) {
        if (terminalFailureMessage != 0) {
            if (result is AuthenticationOutcome.Verified) result.close()
            return
        }
        if (result is AuthenticationOutcome.Rejected) {
            val failure = unlockFailure(result.error)
            if (unlockRetry.retryable(failure)) {
                // The vault is untouched — nothing was derived and no session started — so a wrong
                // password is another attempt, not the end of the app. This used to finish the
                // activity, and the frame read that cancellation as a terminal failure and closed
                // OfflineOTP on one typo.
                stayForFailure(failure, R.string.settings_toast_biometric_wrong_password)
            } else if (result.error == AuthenticationError.LEGACY_MIGRATION_FAILED)
                showTerminalFailure(R.string.settings_toast_auth_upgrade_failed)
            else finishWithResult(false, null)
            return
        }
        val verified = result as AuthenticationOutcome.Verified
        try {
            if (!VaultSession.isCurrent(verified.generation)) finishWithResult(false, null)
            else if (authForeground && sharedAuthentication?.enableBiometrics == true && canEnrollBiometrics()) {
                val generation = verified.generation
                passwordEnrollment.start(verified.key.takeBytes(), generation) { key ->
                    finishWithResult(key != null, key, generation)
                }
                publishAuthentication()
            } else finishWithResult(true, verified.key.takeBytes(), verified.generation)
        } finally {
            verified.close()
        }
    }

    /** The host's own enum mapped onto the shared decision; the rule itself lives in `:ui-contract`. */
    private fun unlockFailure(error: AuthenticationError): UnlockFailureKind = when (error) {
        AuthenticationError.DENIED -> UnlockFailureKind.WRONG_PASSWORD
        AuthenticationError.LEGACY_MIGRATION_FAILED -> UnlockFailureKind.CREDENTIALS_MISSING
        AuthenticationError.INVALID_CONFIGURATION -> UnlockFailureKind.VAULT_UNREADABLE
    }

    /**
     * Keeps the page up after a retryable failure: the sentence, the cleared field and the focus,
     * with no session touched. Only a failure the shared rule calls terminal leaves this page.
     */
    private fun stayForFailure(failure: UnlockFailureKind, messageId: Int) {
        if (!unlockRetry.retryable(failure)) {
            finishWithResult(false, null)
            return
        }
        if (isFinishing()) return
        authTaskRunning = false
        clearPasswordInput()
        sharedAuthentication?.showFeedback(getString(messageId))
        publishAuthentication()
        sharedAuthentication?.requestCredentialFocus()
    }

    /** Terminal failures have no input/action path back to authentication; only acknowledgement. */
    private fun showTerminalFailure(message: Int) {
        terminalFailureMessage = message
        clearPasswordInput()
        sharedAuthentication?.close(); sharedAuthentication = null
        biometricAttempt.cancel(); hardwareAttempt.cancel()
        biometricPending = false; hardwarePending = false
        setContentView(com.fairuniversal.offlineotp.ui.host.TerminalFailureComposeView(this,
            getString(R.string.auth_activity_title), getString(message), getString(R.string.button_ok)) {
                finishWithResult(false, null)
            })
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("terminal_auth_failure", terminalFailureMessage)
    }

    private fun finishWithResult(success: Boolean, encryptionKey: ByteArray?) {
        finishWithResult(success, encryptionKey, VaultSession.generation())
    }

    /**
     * Delivers a successful biometric unlock after the provider's callback has returned.
     *
     * A biometric result arrives inside the provider's own success callback; finishing the activity
     * there makes the provider dismiss into an activity that is already going away, and the process
     * dies right after the unlock instead of opening the vault. Posting the delivery separates the
     * two, and every failure on the way is recorded rather than raised: the person has already
     * authenticated, so a result that cannot be delivered must leave them on the unlock page, never
     * outside the app.
     */
    private fun deliverBiometricKey(vaultKey: ByteArray, expected: Long) {
        val deliver = Runnable {
            try {
                if (!isFinishing() && !isDestroyed())
                    finishWithResult(true, vaultKey, expected)
            } catch (error: Throwable) {
                CrashGuard.record(getApplicationContext(), error, "biometric unlock delivery")
                // A key that could not be handed over is a failed *attempt*, not a verdict: the page
                // stays and the person tries again, exactly as the shared rule says.
                if (!isFinishing()) {
                    sharedAuthentication?.showFeedback(getString(R.string.settings_toast_encryption_auth_failed))
                    publishAuthentication()
                }
            } finally {
                try { vaultKey.fill(0) } catch (_: Exception) { }
            }
        }
        if (!Handler(Looper.getMainLooper()).post(deliver)) deliver.run()
    }

    private fun finishWithResult(success: Boolean, encryptionKey: ByteArray?, expected: Long) {
        clearPasswordInput()
        val data = Intent()
        if (success) passwordEnrollment.appendNotice(data)
        val requested = newEncryption
        if (requested != null && requested.isNotEmpty())
            data.putExtra(Constants.EXTRA_AUTH_NEW_ENCRYPTION, requested)
        var ok = success
        if (encryptionKey != null) {
            ok = ok && VaultSession.offerDerivedKey(encryptionKey, expected)
            Arrays.fill(encryptionKey, 0)
        }
        if (ok)
            setResult(RESULT_OK, data)
        finish()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (dismissComposeDialogOnBack()) return
        passwordEnrollment.cancel()
        finishWithResult(false, null)
        super.onBackPressed()
    }

    override fun onStart() {
        super.onStart()
        authForeground = true
        publishAuthentication()

    }

    override fun onStop() {
        authForeground = false
        passwordEnrollment.cancel()
        biometricAttempt.cancel(); biometricPending = false
        publishAuthentication()
        super.onStop()
    }

    override fun onDestroy() {
        passwordEnrollment.cancel()
        biometricAttempt.close(); hardwareAttempt.close()
        clearPasswordInput()
        sharedAuthentication?.close(); sharedAuthentication = null
        super.onDestroy()
    }

    override fun onVaultLocked() {
        passwordEnrollment.cancel()
        biometricAttempt.cancel(); hardwareAttempt.cancel()
        sharedAuthentication?.close()
        hardwarePending = false
        biometricPending = false
        cancelBackgroundTask()
        clearPasswordInput()
        finish()
    }

    override fun shouldDestroyOnScreenOff(): Boolean {
        return false
    }
}
