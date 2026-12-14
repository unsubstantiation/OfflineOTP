package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.*
import com.fairuniversal.offlineotp.ui.portable.*

/** Only native credential wrapping/storage, session authority and translation. */
object AndroidBackupPasswordSettings {
    fun flow(context: Context, settings: Settings, isAuthorized: () -> Boolean): BackupPasswordFlow {
        val epoch = VaultSession.generation()
        return BackupPasswordFlow(object : BackupPasswordPort {
            override fun generation() = VaultSession.generation()
            override fun authorized() = isAuthorized() && VaultSession.isCurrent(epoch) && VaultSession.getKey() != null
            override fun save(value: String): Boolean = synchronized(VaultSession.MutationLock) {
                authorized() && settings.applySeparateBackupPassword(context, value)
            }
        }) { word -> context.getString(when (word) {
            BackupPasswordText.TITLE -> R.string.settings_title_backup_password
            BackupPasswordText.DESCRIPTION -> R.string.settings_desc_shared_backup_password
            BackupPasswordText.PASSWORD -> R.string.settings_hint_password
            BackupPasswordText.CONFIRMATION -> R.string.settings_hint_password_confirm
            BackupPasswordText.SHOW -> R.string.compose_email_show_password
            BackupPasswordText.HIDE -> R.string.compose_email_hide_password
            BackupPasswordText.SAVE -> R.string.button_ok
            BackupPasswordText.CANCEL -> R.string.button_cancel
            BackupPasswordText.SAVE_FAILED -> R.string.settings_save_failed
        }) }
    }
}
