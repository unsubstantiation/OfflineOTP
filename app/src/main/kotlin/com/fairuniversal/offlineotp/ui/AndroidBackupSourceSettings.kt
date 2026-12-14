package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.*
import com.fairuniversal.offlineotp.ui.portable.*

/** Native preference conversion, full-file capability check and resource/session adapters only. */
object AndroidBackupSourceSettings {
    fun flow(context: Context, settings: Settings, isAuthorized: () -> Boolean): BackupSourceFlow {
        val epoch = VaultSession.generation()
        return BackupSourceFlow(object : BackupSourcePort {
            override fun generation() = VaultSession.generation()
            override fun authorized() = isAuthorized() && VaultSession.isCurrent(epoch) && VaultSession.getKey() != null
            override fun read() = when {
                LoginBackupPolicy.usesVaultCopy(context) -> BackupPasswordSource.VAULT_COPY
                LoginBackupPolicy.usesLoginPassword(context) -> BackupPasswordSource.VAULT_PASSWORD
                else -> BackupPasswordSource.SEPARATE_PASSWORD
            }
            override fun hasLegacyPassword() = settings.hasLegacyBackupPassword(context)
            override fun save(source: BackupPasswordSource, removeLegacy: Boolean): Boolean = synchronized(VaultSession.MutationLock) {
                if (!authorized()) return@synchronized false
                when (source) {
                    BackupPasswordSource.VAULT_COPY -> settings.applyVaultCopyBackupSource(context)
                    BackupPasswordSource.VAULT_PASSWORD -> settings.applyBackupPasswordSource(context, useLogin = true, removeLegacy = removeLegacy)
                    BackupPasswordSource.SEPARATE_PASSWORD -> settings.applyBackupPasswordSource(context, useLogin = false)
                }
            }
        }) { word ->
            val id = when (word) {
                BackupSourceText.TITLE -> R.string.settings_title_backup_password_source
                BackupSourceText.VAULT_PASSWORD -> R.string.settings_backup_password_source_app
                BackupSourceText.SEPARATE_PASSWORD -> R.string.settings_backup_password_source_separate
                BackupSourceText.REMOVE_TITLE -> R.string.settings_dialog_title_remove_old_backup_password
                BackupSourceText.REMOVE_WARNING -> R.string.settings_dialog_msg_remove_old_backup_password
                BackupSourceText.SAVE -> R.string.button_ok
                BackupSourceText.CANCEL -> R.string.button_cancel
                BackupSourceText.SAVE_FAILED -> R.string.settings_save_failed
                BackupSourceText.REMOVE_FAILED -> R.string.settings_toast_remove_old_backup_password_failed
                BackupSourceText.MIGRATION_REQUIRED -> R.string.settings_backup_vault_copy_requires_migration
                BackupSourceText.VAULT_COPY, BackupSourceText.INTRO -> null
            }
            if (id == null) word.fallback else context.getString(id)
        }
    }
}
