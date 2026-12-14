package com.fairuniversal.offlineotp.Utilities

import android.content.Intent
import androidx.fragment.app.FragmentActivity
import com.fairuniversal.offlineotp.R

/** Owns the verified key until enrollment terminates. Never retains a password or saves state.
 * A lifecycle/generation cancellation revokes the write and wipes the key before stale callbacks.
 */
internal class PasswordBiometricEnrollment(
    private val activity: FragmentActivity,
    private val persist: (FragmentActivity, ByteArray, () -> Boolean, (Boolean, BiometricKeyStore.BiometricError?) -> Unit) -> Unit =
        { host, bytes, permitted, result -> BiometricKeyStore.save(host, bytes, permitted, result) }
) {
    private var notice: Int? = null
    private var key: ByteArray? = null
    private var completion: ((ByteArray?) -> Unit)? = null
    val pending: Boolean get() = key != null

    /** Takes ownership of [verifiedKey]; the callback may use it synchronously, then it is wiped. */
    fun start(verifiedKey: ByteArray, generation: Long, onComplete: (ByteArray?) -> Unit) {
        check(!pending)
        notice = null
        key = verifiedKey
        completion = onComplete
        fun current() = key === verifiedKey && !activity.isFinishing() && !activity.isDestroyed() &&
            VaultSession.isCurrent(generation)
        try {
            persist(activity, verifiedKey, { current() }) persisted@{ success, error ->
                if (key !== verifiedKey) return@persisted
                if (!current()) { cancel(); return@persisted }
                notice = if (success) R.string.settings_toast_biometric_turned_on else when (error) {
                    BiometricKeyStore.BiometricError.CANCELLED -> R.string.settings_toast_biometric_cancelled
                    BiometricKeyStore.BiometricError.NOT_ENROLLED -> R.string.settings_toast_biometric_not_enrolled
                    BiometricKeyStore.BiometricError.UNAVAILABLE -> R.string.settings_toast_biometric_unavailable
                    BiometricKeyStore.BiometricError.LOCKED_OUT -> R.string.settings_toast_biometric_locked_out
                    else -> R.string.settings_toast_biometric_save_failed
                }
                // Enrollment is optional: cancellation/failure must not discard a valid password unlock.
                complete(true)
            }
        } catch (_: Exception) {
            if (key === verifiedKey) {
                notice = R.string.settings_toast_biometric_save_failed
                complete(VaultSession.isCurrent(generation) && !activity.isFinishing() && !activity.isDestroyed())
            }
        }
    }

    private fun complete(accepted: Boolean) {
        val owned = key ?: return
        val callback = completion
        key = null
        completion = null
        try { callback?.invoke(if (accepted) owned else null) } finally { owned.fill(0) }
    }

    fun cancel() {
        notice = null
        complete(false)
    }

    fun appendNotice(result: Intent) {
        notice?.let { result.putExtra(NOTICE, it) }
    }

    companion object {
        private const val NOTICE = "biometric_enrollment_notice"
        /** Resource identity only, whitelisted; never display arbitrary activity-result text. */
        fun readNotice(result: Intent?): Int? = when (val value = result?.getIntExtra(NOTICE, 0)) {
            R.string.settings_toast_biometric_turned_on,
            R.string.settings_toast_biometric_cancelled,
            R.string.settings_toast_biometric_not_enrolled,
            R.string.settings_toast_biometric_unavailable,
            R.string.settings_toast_biometric_locked_out,
            R.string.settings_toast_biometric_save_failed -> value
            else -> null
        }
    }
}
