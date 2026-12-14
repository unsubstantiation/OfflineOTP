package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.*
import com.fairuniversal.offlineotp.ui.portable.*

/** Native enum/resource conversion and device/session capabilities only. */
object AndroidAuthenticationSelection {
    fun flow(context: Context, settings: Settings, isAuthorized: () -> Boolean): AuthenticationSelectionFlow {
        val epoch = VaultSession.generation()
        return AuthenticationSelectionFlow(object : AuthenticationSelectionPort {
            override fun generation() = VaultSession.generation()
            override fun authorized() = isAuthorized() && VaultSession.isCurrent(epoch) && VaultSession.getKey() != null
            override fun current() = AuthenticationMethod.valueOf(settings.getAuthMethod().name)
            override fun passwordEncryption() = settings.getEncryption() == Constants.EncryptionType.PASSWORD
            override fun deviceSecure() = (context.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager)?.isKeyguardSecure() == true
            override fun labels(): Map<AuthenticationMethod, String>? {
                val labels = context.resources.getStringArray(R.array.settings_entries_auth).toList()
                // This legacy resource has a fixed native enum catalog, converted before common ordering.
                val native = listOf(Constants.AuthMethod.NONE, Constants.AuthMethod.PASSWORD, Constants.AuthMethod.DEVICE)
                if (labels.size != native.size) return null
                return native.zip(labels).associate { (method, label) -> AuthenticationMethod.valueOf(method.name) to label }
            }
        }) { word ->
            val id = when (word) {
                AuthenticationSelectionText.TITLE -> R.string.settings_title_auth
                AuthenticationSelectionText.CONFIRM -> R.string.button_ok
                AuthenticationSelectionText.CANCEL -> R.string.button_cancel
                AuthenticationSelectionText.PASSWORD_REQUIRED -> R.string.settings_dialog_msg_auth_invalid_with_encryption
                AuthenticationSelectionText.DEVICE_NOT_SECURE -> R.string.settings_toast_auth_device_not_secure
                AuthenticationSelectionText.UNAVAILABLE -> R.string.settings_save_failed
            }
            context.getString(id)
        }
    }
}
