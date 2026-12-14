package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.ui.portable.*

/** Resource translation and native lifetime authority; no field assembly or password policy. */
object AndroidAuthenticationPasswordEntry {
    fun entry(context: Context, isAuthorized: () -> Boolean): AuthenticationPasswordEntry {
        val epoch = VaultSession.generation()
        return AuthenticationPasswordEntry(object : AuthenticationPasswordEntryPort {
            override fun generation() = VaultSession.generation()
            override fun authorized() = isAuthorized() && VaultSession.isCurrent(epoch) && VaultSession.getKey() != null
        }) { word -> context.getString(when (word) {
            AuthenticationPasswordEntryText.TITLE -> R.string.settings_title_auth
            AuthenticationPasswordEntryText.DESCRIPTION, AuthenticationPasswordEntryText.PASSWORD -> R.string.settings_hint_password
            AuthenticationPasswordEntryText.CONFIRMATION -> R.string.settings_hint_password_confirm
            AuthenticationPasswordEntryText.SHOW -> R.string.compose_email_show_password
            AuthenticationPasswordEntryText.HIDE -> R.string.compose_email_hide_password
            AuthenticationPasswordEntryText.CONFIRM -> R.string.button_ok
            AuthenticationPasswordEntryText.CANCEL -> R.string.button_cancel
        }) }
    }
}
