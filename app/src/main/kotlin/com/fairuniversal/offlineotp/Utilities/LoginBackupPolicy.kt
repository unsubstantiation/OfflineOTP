package com.fairuniversal.offlineotp.Utilities

import android.content.Context
import com.fairuniversal.offlineotp.R

/** What protects automatic backups: a vault copy, the vault password, or a separate password. */
internal object LoginBackupPolicy {
    const val VAULT_COPY = "internal_auto_backup_vault_copy"
    fun usesVaultCopy(context: Context): Boolean =
        AppPreferences.getDefaultSharedPreferences(context).getBoolean(VAULT_COPY, false)

    fun usesLoginPassword(context: Context): Boolean = !usesVaultCopy(context) &&
        AppPreferences.getDefaultSharedPreferences(context)
            .getBoolean(context.getString(R.string.settings_key_auto_backup_use_login), true)
}
