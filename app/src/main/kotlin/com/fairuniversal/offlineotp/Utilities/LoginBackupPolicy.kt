package com.fairuniversal.offlineotp.Utilities

import android.content.Context
import com.fairuniversal.offlineotp.R

/** Chooses the login-derived key without changing an existing separate-password configuration. */
internal object LoginBackupPolicy {
    const val VAULT_COPY = "internal_auto_backup_vault_copy"
    fun usesVaultCopy(context: Context): Boolean =
        AppPreferences.getDefaultSharedPreferences(context).getBoolean(VAULT_COPY, false)

    fun usesLoginPassword(context: Context): Boolean {
        if (usesVaultCopy(context)) return false
        val prefs = AppPreferences.getDefaultSharedPreferences(context)
        val key = context.getString(R.string.settings_key_auto_backup_use_login)
        if (prefs.contains(key)) return prefs.getBoolean(key, false)
        // Existing installations that configured a separate backup password keep using it until
        // they explicitly opt in. Fresh installations default to the app-password path.
        val legacy = prefs.getString(context.getString(R.string.settings_key_backup_password_enc), "")
        val oldPlain = prefs.getString(context.getString(R.string.settings_key_backup_password), "")
        return legacy.isNullOrEmpty() && oldPlain.isNullOrEmpty()
    }
}
