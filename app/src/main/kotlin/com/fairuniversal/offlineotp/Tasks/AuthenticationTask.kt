package com.fairuniversal.offlineotp.Tasks

import android.content.Context

import com.fairuniversal.offlineotp.Utilities.DatabaseHelper
import com.fairuniversal.offlineotp.Utilities.InputPolicy
import com.fairuniversal.offlineotp.Utilities.LoginBackupKey
import com.fairuniversal.offlineotp.Utilities.SessionState
import com.fairuniversal.offlineotp.Utilities.VaultSession

import java.io.IOException

/** Opens the vault with a password, returning a generation-bound derived key on success. */
open class AuthenticationTask(context: Context, plainPassword: String?) :
        UiBasedBackgroundTask<AuthenticationOutcome>() {
    @Volatile private var plainPassword: String? = plainPassword
    protected override fun onCancellation() { plainPassword = null }
    private val applicationContext = context.getApplicationContext()

    protected override fun discardResult(result: AuthenticationOutcome) {
        if (result is AuthenticationOutcome.Verified) result.close()
    }

    /** The vault file is its own authority: its header carries the KDF parameters, its tag decides. */
    protected override fun doInBackground(): AuthenticationOutcome {
        val password = plainPassword.also { plainPassword = null }
        if (isCanceled() || password == null || password.length > InputPolicy.MAX_TEXT_CHARS) return AuthenticationOutcome.Rejected(AuthenticationError.DENIED)
        return try {
            val raw = DatabaseHelper.portableRecoveryKey(applicationContext, password).encoded
            try {
                if (isCanceled()) AuthenticationOutcome.Rejected(AuthenticationError.DENIED)
                else {
                    offerLoginBackupKey(password)
                    AuthenticationOutcome.verified(raw, taskGeneration())
                }
            } finally { raw.fill(0) }
        } catch (_: IOException) { AuthenticationOutcome.Rejected(AuthenticationError.VAULT_UNREADABLE) }
        catch (_: Exception) { AuthenticationOutcome.Rejected(AuthenticationError.DENIED) }
    }

    /** Derive a separate, session-only backup key after a real password unlock. */
    private fun offerLoginBackupKey(password: String) {
        if (isCanceled() || VaultSession.snapshot() !is SessionState.Unlocking) return
        try {
            LoginBackupKey.derive(password).use { candidate ->
                if (!isCanceled()) VaultSession.offerBackupKey(candidate, taskGeneration())
            }
        } catch (_: Exception) {
            // Authentication can still succeed. Automatic backup remains unavailable until a
            // password unlock successfully derives its key; never fall back to a weaker key.
        }
    }
}
