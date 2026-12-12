package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.ThunderbirdImportStrings

/** Android resolves every shared Thunderbird-preview word through resources, including the count. */
object AndroidThunderbirdImportStrings {
    fun of(context: Context): ThunderbirdImportStrings {
        val res = context.resources
        return ThunderbirdImportStrings(
            title = res.getString(R.string.thunderbird_import),
            reading = res.getString(R.string.compose_thunderbird_import_reading),
            failed = res.getString(R.string.compose_thunderbird_import_read_failed),
            preparing = res.getString(R.string.compose_thunderbird_import_preparing),
            question = { count -> res.getString(R.string.compose_thunderbird_import_question, count) },
            importAction = res.getString(R.string.button_ok),
            close = res.getString(R.string.compose_close),
            cancel = res.getString(R.string.button_cancel)
        )
    }
}
