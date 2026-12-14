package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.ui.portable.*

/** Native state/enum conversion, resource translation and session authority only. */
object AndroidKeyStoreReset {
    fun flow(context: Context, settings: Settings, isAuthorized: () -> Boolean): KeyStoreResetFlow {
        val epoch = VaultSession.generation()
        return KeyStoreResetFlow(object : KeyStoreResetPort {
            override fun generation() = VaultSession.generation()
            override fun authorized() = isAuthorized() && VaultSession.isCurrent(epoch) && VaultSession.getKey() != null
            override fun specialFeaturesEnabled() = settings.getSpecialFeatures()
            override fun encryption() = VaultEncryptionMethod.valueOf(settings.getEncryption().name)
        }) { word ->
            val id = when (word) {
                KeyStoreResetText.TITLE -> R.string.settings_dialog_title_clear_keystore
                KeyStoreResetText.PASSWORD_WARNING -> R.string.settings_dialog_msg_clear_keystore_password
                KeyStoreResetText.DEVICE_WARNING -> R.string.settings_dialog_msg_clear_keystore_keystore
                KeyStoreResetText.CONFIRM -> R.string.button_ok
                KeyStoreResetText.CANCEL -> R.string.button_cancel
                KeyStoreResetText.UNAVAILABLE -> null
            }
            if (id == null) word.fallback else context.getString(id)
        }
    }
}
