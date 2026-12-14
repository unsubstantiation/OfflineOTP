package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.BiometricKeyStore
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.ui.portable.*

/** Native session/key-store capabilities and translation only. */
object AndroidBiometricDisable {
    fun flow(context: Context, isAuthorized: () -> Boolean): BiometricDisableFlow {
        val epoch = VaultSession.generation()
        return BiometricDisableFlow(object : BiometricDisablePort {
            override fun generation() = VaultSession.generation()
            override fun authorized() = isAuthorized() && VaultSession.isCurrent(epoch) && VaultSession.getKey() != null
            override fun enabled() = BiometricKeyStore.isEnabled(context)
            override fun disable(): Boolean = synchronized(VaultSession.MutationLock) {
                if (!authorized()) return@synchronized false
                BiometricKeyStore.clear(context)
                !BiometricKeyStore.isEnabled(context) && !BiometricKeyStore.hasStoredKey(context)
            }
        }) { word -> context.getString(when (word) {
            BiometricDisableText.TITLE -> R.string.biometric_disable_setting
            BiometricDisableText.WARNING -> R.string.biometric_disable_confirmation
            BiometricDisableText.CONFIRM -> R.string.button_ok
            BiometricDisableText.CANCEL -> R.string.button_cancel
            BiometricDisableText.FAILED -> R.string.settings_save_failed
            BiometricDisableText.COMPLETE -> R.string.settings_toast_biometric_turned_off
        }) }
    }
}
