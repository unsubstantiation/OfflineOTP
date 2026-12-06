package com.fairuniversal.offlineotp.Activities

import android.content.Context
import com.fairuniversal.offlineotp.domain.UnlockAttemptPolicy
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewStub
import android.view.WindowManager.LayoutParams
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast

import androidx.appcompat.widget.Toolbar

import com.google.android.material.textfield.TextInputLayout

import com.fairuniversal.offlineotp.ui.host.AuthenticationComposeView
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Tasks.AuthenticationError
import com.fairuniversal.offlineotp.Tasks.AuthenticationOutcome
import com.fairuniversal.offlineotp.Tasks.AuthenticationTask
import com.fairuniversal.offlineotp.Tasks.TaskFailure
import com.fairuniversal.offlineotp.Utilities.BiometricKeyStore
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.Constants.AuthMethod
import com.fairuniversal.offlineotp.Utilities.EditorActionHelper
import com.fairuniversal.offlineotp.Utilities.HardwareUnlockStore
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.View.AutoFillable.AutoFillableTextInputEditText

import java.util.Arrays

/** Prompts for the password or PIN and hands the derived key to [VaultSession]. */
open class AuthenticateActivity : BackgroundTaskActivity<AuthenticationOutcome>(),
    TextView.OnEditorActionListener, View.OnClickListener {

    private val autoFillTextListener = AutoFillableTextInputEditText.AutoFillTextListener { text ->
        startAuthTask(text.toString())
    }

    private var sharedAuthentication: AuthenticationComposeView? = null
    private var authForeground = false
    private var authTaskRunning = false

    private fun publishAuthentication() {
        sharedAuthentication?.render(authTaskRunning || hardwarePending || biometricPending,
            hardwareButton?.visibility == View.VISIBLE, biometricButton?.visibility == View.VISIBLE, authForeground)
    }

    private var authMethod: AuthMethod = AuthMethod.NONE
    private var newEncryption: String? = ""
    private var existingAuthCredentials: String = ""
    private var isAuthUpgrade: Boolean = false

    private var passwordLayout: TextInputLayout? = null
    private var passwordInput: AutoFillableTextInputEditText? = null
    private var unlockButton: Button? = null
    private var hardwareButton: Button? = null
    private var hardwarePending = false
    private var hardwareGeneration = -1L
    private var biometricButton: Button? = null
    private var biometricPending = false
    private var biometricGeneration = -1L
    private var biometricAutoShown = false
    private val biometricAttempt = UnlockAttemptPolicy()
    private var biometricTicket = 0L
    private val hardwareAttempt = UnlockAttemptPolicy()
    private var hardwareTicket = 0L
    private var unlockProgress: ProgressBar? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyScreenshotPolicyForForeground()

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
            Toast.makeText(this, R.string.auth_toast_password_missing, Toast.LENGTH_LONG).show()
            finishWithResult(false, null)
            return
        }
        // Only password authentication uses this screen.
        if (authMethod != AuthMethod.PASSWORD) {
            finishWithResult(false, null)
            return
        }

        setTitle(R.string.auth_activity_title)
        setContentView(R.layout.activity_container)
        initToolbar()
        initPasswordViews()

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
            passwordInput?.postDelayed({ if (!isFinishing() && authForeground) triggerBiometricUnlock() }, 300)
        }
    }

    private fun initToolbar() {
        val toolbar = requireNotNull(findViewById<Toolbar>(R.id.container_toolbar))
        toolbar.setNavigationIcon(null)
        setSupportActionBar(toolbar)
        toolbar.visibility = View.GONE // Shared Compose owns title/navigation.
    }

    private fun initPasswordViews() {
        val stub = requireNotNull(findViewById<ViewStub>(R.id.container_stub))
        stub.setLayoutResource(R.layout.content_authenticate)
        val v = stub.inflate()

        initPasswordLabelView(v)
        initPasswordLayoutView(v)
        initPasswordInputView(v)
        initUnlockViews(v)
        val field = requireNotNull(passwordLayout)
        // Move the same input widget into Compose: retain autofill hints/listeners, visibility
        // toggle and platform protection flags without copying passwords into Compose state.
        val legacy = (v as ViewGroup).getChildAt(0) as ViewGroup
        legacy.removeView(field)
        val labelMsg = getIntent()?.getIntExtra(Constants.EXTRA_AUTH_MESSAGE, R.string.auth_msg_authenticate)
            ?: R.string.auth_msg_authenticate
        val shared = AuthenticationComposeView(this, field, getString(R.string.auth_activity_title), getString(labelMsg),
            getString(R.string.auth_button_unlock), getString(R.string.compose_unlocking),
            getString(R.string.hardware_unlock_button), getString(R.string.biometric_unlock_button)) { key ->
            if (authForeground && !isFinishing()) {
                when (key) {
                    "unlock" -> unlockButton?.performClick()
                    "hardware" -> hardwareButton?.performClick()
                    "biometric" -> biometricButton?.performClick()
                }
                publishAuthentication()
            }
        }
        sharedAuthentication = shared
        v.addView(shared, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        publishAuthentication()
    }

    private fun initPasswordLabelView(v: View) {
        val labelMsg = getIntent()?.getIntExtra(Constants.EXTRA_AUTH_MESSAGE, R.string.auth_msg_authenticate)
            ?: R.string.auth_msg_authenticate
        val passwordLabel = requireNotNull(v.findViewById<TextView>(R.id.passwordLabel))
        passwordLabel.setText(labelMsg)
    }

    private fun initPasswordLayoutView(v: View) {
        val layout = requireNotNull(v.findViewById<TextInputLayout>(R.id.passwordLayout))
        passwordLayout = layout
        layout.hint = getString(R.string.auth_hint_password)
        if (settings!!.getBlockAccessibility()) {
            layout.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS)
        }
        if (settings!!.getBlockAutofill()) {
            layout.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS)
        }
    }

    private fun initPasswordInputView(v: View) {
        val input = requireNotNull(v.findViewById<AutoFillableTextInputEditText>(R.id.passwordEdit))
        passwordInput = input
        input.isSaveEnabled = false
        input.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        input.transformationMethod = PasswordTransformationMethod.getInstance()
        input.setOnEditorActionListener(this)
    }

    private fun initUnlockViews(v: View) {
        val button = requireNotNull(v.findViewById<Button>(R.id.buttonUnlock))
        unlockButton = button
        button.setOnClickListener(this)
        unlockProgress = requireNotNull(v.findViewById<ProgressBar>(R.id.unlockProgress))
        val hardware = requireNotNull(v.findViewById<Button>(R.id.buttonHardwareUnlock))
        hardwareButton = hardware
        val allowed = getIntent()?.getBooleanExtra(Constants.EXTRA_AUTH_ALLOW_HARDWARE, false) == true &&
            newEncryption.isNullOrEmpty() && authMethod == AuthMethod.PASSWORD &&
            settings?.getEncryption() == Constants.EncryptionType.PASSWORD && HardwareUnlockStore.read(this) != null
        hardware.visibility = if (allowed) View.VISIBLE else View.GONE
        hardware.setOnClickListener {
            if (!hardwarePending && !biometricPending && !authTaskRunning && authForeground && allowed) {
                sharedAuthentication?.clearFeedback()
                clearPasswordInput()
                hardwarePending = true
                hardwareGeneration = VaultSession.generation()
                hardwareTicket = hardwareAttempt.start(hardwareGeneration, authForeground && !isFinishing())
                if (hardwareTicket == 0L) { hardwarePending = false; return@setOnClickListener }
                startActivityForResult(Intent(this, HardwareUnlockActivity::class.java), Constants.INTENT_AUTH_HARDWARE)
            }
        }
        val biometric = requireNotNull(v.findViewById<Button>(R.id.buttonBiometricUnlock))
        biometricButton = biometric
        val biometricAllowed = shouldOfferBiometric()
        biometric.visibility = if (biometricAllowed) View.VISIBLE else View.GONE
        biometric.setOnClickListener {
            if (!biometricPending && biometricAllowed) {
                clearPasswordInput()
                triggerBiometricUnlock()
            }
        }
    }

    private fun shouldOfferBiometric(): Boolean {
        if (!newEncryption.isNullOrEmpty()) return false
        if (authMethod != AuthMethod.PASSWORD) return false
        if (settings?.getEncryption() != Constants.EncryptionType.PASSWORD) return false
        if (!BiometricKeyStore.isEnabled(this)) return false
        if (!BiometricKeyStore.hasStoredKey(this)) return false
        return BiometricKeyStore.availability(this).isAvailable
    }

    private fun triggerBiometricUnlock() {
        if (biometricPending || hardwarePending || authTaskRunning || !authForeground || isFinishing()) return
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
                    finishWithResult(true, vaultKey, expected)
                    try { vaultKey.fill(0) } catch (_: Exception) { }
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
                    biometricButton?.visibility = View.GONE
                }
                BiometricKeyStore.BiometricError.NOT_ENROLLED,
                BiometricKeyStore.BiometricError.UNAVAILABLE -> biometricButton?.visibility = View.GONE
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
        val input = passwordInput ?: return
        clearPasswordInput()
        input.requestFocus()
        val keyboard = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        keyboard.showSoftInput(input, 0)
    }

    private fun clearPasswordInput() {
        passwordInput?.setText("")
    }

    override fun setupUiForTaskState(isTaskRunning: Boolean) {
        authTaskRunning = isTaskRunning
        publishAuthentication()
        val layout = passwordLayout ?: return
        layout.isEnabled = !isTaskRunning
        passwordInput?.isEnabled = !isTaskRunning
        unlockButton?.isEnabled = !isTaskRunning
        hardwareButton?.isEnabled = !isTaskRunning
        biometricButton?.isEnabled = !isTaskRunning
        unlockButton?.visibility = if (isTaskRunning) View.INVISIBLE else View.VISIBLE
        unlockProgress?.visibility = if (isTaskRunning) View.VISIBLE else View.GONE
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

    override fun onClick(view: View) {
        val text = passwordInput?.text
        startAuthTask(text?.toString() ?: "")
    }

    override fun onEditorAction(v: TextView?, actionId: Int, event: KeyEvent?): Boolean {
        if (EditorActionHelper.isActionDoneOrKeyboardEnter(actionId, event)) {
            startAuthTask(v?.text?.toString() ?: "")
            return true
        }
        return false
    }

    private fun startAuthTask(plainPassword: String) {
        if (!authForeground || authTaskRunning || biometricPending || hardwarePending || isFinishing()) return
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
        finishWithResult(false, null)
    }

    override fun onTaskResult(result: AuthenticationOutcome) {
        if (result is AuthenticationOutcome.Rejected) {
            if (result.error == AuthenticationError.LEGACY_MIGRATION_FAILED)
                Toast.makeText(this, R.string.settings_toast_auth_upgrade_failed, Toast.LENGTH_LONG).show()
            finishWithResult(false, null)
            return
        }
        val verified = result as AuthenticationOutcome.Verified
        try {
            if (!VaultSession.isCurrent(verified.generation)) finishWithResult(false, null)
            else finishWithResult(true, verified.key.takeBytes(), verified.generation)
        } finally {
            verified.close()
        }
    }

    private fun finishWithResult(success: Boolean, encryptionKey: ByteArray?) {
        finishWithResult(success, encryptionKey, VaultSession.generation())
    }

    private fun finishWithResult(success: Boolean, encryptionKey: ByteArray?, expected: Long) {
        clearPasswordInput()
        val data = Intent()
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
        finishWithResult(false, null)
        super.onBackPressed()
    }

    override fun onStart() {
        super.onStart()
        authForeground = true
        publishAuthentication()
        val input = passwordInput
        if (input != null && settings!!.getAutoUnlockAfterAutofill()) {
            input.setAutoFillTextListener(autoFillTextListener)
        }
    }

    override fun onStop() {
        authForeground = false
        biometricAttempt.cancel(); biometricPending = false
        publishAuthentication()
        passwordInput?.setAutoFillTextListener(null)
        super.onStop()
    }

    override fun onDestroy() {
        biometricAttempt.close(); hardwareAttempt.close()
        clearPasswordInput()
        sharedAuthentication?.close(); sharedAuthentication = null
        passwordInput?.setAutoFillTextListener(null)
        super.onDestroy()
    }

    override fun onVaultLocked() {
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
