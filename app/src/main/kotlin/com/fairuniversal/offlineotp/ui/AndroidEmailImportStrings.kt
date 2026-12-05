package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.EmailImportStrings

/**
 * The Android face of the shared FairEmail backup import.
 *
 * `EmailImportPasswordComposeView` opens it when the vault reads an encrypted FairEmail backup, so all nine
 * messages are translated: `compose_email_import_*`, with the button reusing `compose_cancel`. The account
 * count is a `%1$d` placeholder so it can move in translation.
 *
 * Parity is checked by `scripts/tests/test_email_import_strings.py`.
 */
object AndroidEmailImportStrings {
    fun of(context: Context): EmailImportStrings {
        val res = context.resources
        return EmailImportStrings(
            title = res.getString(R.string.compose_email_import_title),
            note = res.getString(R.string.compose_email_import_note),
            passwordField = res.getString(R.string.compose_email_import_password),
            reading = res.getString(R.string.compose_email_import_reading),
            readyLine = { count -> res.getString(R.string.compose_email_import_ready, count) },
            failure = res.getString(R.string.compose_email_import_failure),
            readAction = res.getString(R.string.compose_email_import_read_action),
            importAction = res.getString(R.string.compose_email_import_import_action),
            cancel = res.getString(R.string.compose_cancel)
        )
    }
}
