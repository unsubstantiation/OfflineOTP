package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.SharedPasswordImportStrings

/**
 * The Android face of the shared browser/password-file import.
 *
 * `PasswordImportComposeView` opens it from the vault, so all thirteen messages are translated:
 * `compose_password_import_*`, with the buttons reusing `compose_cancel`. The two modes are four separate
 * names rather than a shared noun plus an English "Selected: " prefix, so a language that marks the
 * selected state differently can say it its own way.
 *
 * Parity is checked by `scripts/tests/test_shared_password_import_strings.py`.
 */
object AndroidSharedPasswordImportStrings {
    fun of(context: Context): SharedPasswordImportStrings {
        val res = context.resources
        return SharedPasswordImportStrings(
            title = res.getString(R.string.compose_password_import_title),
            note = res.getString(R.string.compose_password_import_note),
            individual = res.getString(R.string.compose_password_import_individual),
            individualSelected = res.getString(R.string.compose_password_import_individual_selected),
            archive = res.getString(R.string.compose_password_import_archive),
            archiveSelected = res.getString(R.string.compose_password_import_archive_selected),
            modesNote = res.getString(R.string.compose_password_import_modes_note),
            reading = res.getString(R.string.compose_password_import_reading),
            readyLine = { count -> res.getString(R.string.compose_password_import_ready, count) },
            failure = res.getString(R.string.compose_password_import_failure),
            readAction = res.getString(R.string.compose_password_import_read_action),
            importAction = res.getString(R.string.compose_password_import_import_action),
            cancel = res.getString(R.string.compose_cancel)
        )
    }
}
