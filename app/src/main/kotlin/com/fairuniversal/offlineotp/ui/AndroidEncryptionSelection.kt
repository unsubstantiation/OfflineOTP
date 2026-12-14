package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.*
import com.fairuniversal.offlineotp.ui.portable.*

/** Native enum/catalog conversion, presence-only credential and session capabilities. */
object AndroidEncryptionSelection {
    fun flow(context: Context, settings: Settings, isAuthorized: () -> Boolean): EncryptionSelectionFlow {
        val epoch = VaultSession.generation()
        return EncryptionSelectionFlow(object : EncryptionSelectionPort {
            override fun generation() = VaultSession.generation()
            override fun authorized() = isAuthorized() && VaultSession.isCurrent(epoch) && VaultSession.getKey() != null
            override fun current() = VaultEncryptionMethod.valueOf(settings.getEncryption().name)
            override fun portableVault() = DatabaseHelper.isPortableVault(context)
            override fun passwordAuthentication() = settings.getAuthMethod() == Constants.AuthMethod.PASSWORD
            override fun hasPassword() = settings.getAuthCredentials().isNotEmpty()
            override fun labels(): Map<VaultEncryptionMethod, String>? {
                val values = context.resources.getStringArray(R.array.settings_values_encryption).toList()
                val labels = context.resources.getStringArray(R.array.settings_entries_encryption).toList()
                if (values.size != labels.size || values.distinct().size != values.size) return null
                return try {
                    values.zip(labels).associate { (value, label) ->
                        VaultEncryptionMethod.valueOf(value.uppercase(java.util.Locale.ROOT)) to label
                    }.takeIf { it.size == values.size }
                } catch (_: IllegalArgumentException) { null }
            }
        }) { word ->
            val id = when (word) {
                EncryptionSelectionText.TITLE -> R.string.settings_title_encryption
                EncryptionSelectionText.WARNING_TITLE -> R.string.settings_dialog_title_warning
                EncryptionSelectionText.WARNING -> R.string.settings_dialog_msg_encryption_change
                EncryptionSelectionText.PASSWORD_AUTH_REQUIRED -> R.string.settings_dialog_msg_encryption_invalid_with_auth
                EncryptionSelectionText.PASSWORD_REQUIRED -> R.string.settings_dialog_msg_encryption_invalid_without_credentials
                EncryptionSelectionText.UNAVAILABLE -> R.string.settings_save_failed
                EncryptionSelectionText.CONFIRM -> R.string.button_ok
                EncryptionSelectionText.CANCEL -> R.string.button_cancel
                EncryptionSelectionText.PORTABLE -> null
            }
            if (id == null) word.fallback else context.getString(id)
        }
    }
}
