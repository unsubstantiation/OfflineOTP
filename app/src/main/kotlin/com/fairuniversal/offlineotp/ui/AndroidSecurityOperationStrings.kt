package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.portable.SecurityOperationText

/** Translation only; result and progress presentation vocabulary is common. */
object AndroidSecurityOperationStrings {
    fun text(context: Context, word: SecurityOperationText): String = context.getString(when (word) {
        SecurityOperationText.AUTH_FAILED -> R.string.settings_toast_encryption_auth_failed
        SecurityOperationText.NO_KEY -> R.string.settings_toast_encryption_no_key
        SecurityOperationText.TITLE -> R.string.settings_activity_title
        SecurityOperationText.WORKING -> R.string.settings_toast_encryption_changing
        SecurityOperationText.SUCCESS -> R.string.settings_toast_encryption_change_success
        SecurityOperationText.FAILED -> R.string.settings_toast_encryption_change_failed
        SecurityOperationText.BACKUP_FAILED -> R.string.settings_toast_encryption_backup_failed
    })
}
