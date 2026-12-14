package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.portable.VaultOperationStrings

/** Resource adapter only. Checklist layout, default selection and stage labels are common policy. */
object AndroidCredentialExportStrings {
    fun of(context: Context) = VaultOperationStrings(
        exportFairEmail = context.getString(R.string.email_export_select),
        exportThunderbirdCsv = context.getString(R.string.thunderbird_export_select),
        emailExportWarning = context.getString(R.string.email_export_warning),
        thunderbirdExportWarning = context.getString(R.string.thunderbird_export_warning),
        exportFairEmailAction = context.getString(R.string.email_export),
        exportThunderbirdAction = context.getString(R.string.thunderbird_export),
        cancel = context.getString(R.string.button_cancel)
    )
}
