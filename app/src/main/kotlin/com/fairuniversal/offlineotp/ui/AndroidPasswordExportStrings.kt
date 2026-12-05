package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.PasswordExportStrings

/**
 * The Android face of the shared browser-password CSV chooser.
 *
 * Six messages from `compose_password_export_*`, the button reusing `compose_cancel`. Both formatters keep
 * their placeholders: the excluded line takes two counts (`%1$d`, `%2$d`) and the group label takes a
 * position, a browser name and a count (`%1$d`, `%2$s`, `%3$d`), so a translation can reorder them.
 *
 * Parity is checked by `scripts/tests/test_password_export_strings.py`.
 */
object AndroidPasswordExportStrings {
    fun of(context: Context): PasswordExportStrings {
        val res = context.resources
        return PasswordExportStrings(
            title = res.getString(R.string.compose_password_export_title),
            note = res.getString(R.string.compose_password_export_note),
            excludedLine = { records, archives ->
                res.getString(R.string.compose_password_export_excluded, records, archives)
            },
            empty = res.getString(R.string.compose_password_export_empty),
            groupLabel = { number, browser, records ->
                res.getString(R.string.compose_password_export_group, number, browser, records)
            },
            cancel = res.getString(R.string.compose_cancel)
        )
    }
}
