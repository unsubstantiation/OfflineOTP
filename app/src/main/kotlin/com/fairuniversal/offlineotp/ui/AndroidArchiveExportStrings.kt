package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.ArchiveExportStrings

/**
 * The Android face of the shared password-archive export chooser.
 *
 * `MainActivity` opens it from two places in the vault, so all five messages are translated:
 * `compose_archive_export_*`, with the button reusing `compose_cancel`. The archive line is a formatter with
 * two placeholders — a positional number and the stored label — so a translation can order them freely.
 *
 * Parity is checked by `scripts/tests/test_archive_export_strings.py`.
 */
object AndroidArchiveExportStrings {
    fun of(context: Context): ArchiveExportStrings {
        val res = context.resources
        return ArchiveExportStrings(
            title = res.getString(R.string.compose_archive_export_title),
            note = res.getString(R.string.compose_archive_export_note),
            empty = res.getString(R.string.compose_archive_export_empty),
            archiveLine = { index, label ->
                res.getString(R.string.compose_archive_export_line, index, label)
            },
            cancel = res.getString(R.string.compose_cancel)
        )
    }
}
