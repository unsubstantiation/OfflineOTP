package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.LinScpExportStrings

/**
 * The Android face of the shared LinSCP export prompt.
 *
 * `VaultComposeView` opens `LinScpExportDialog` from the SSH entry editor, so every message on it is
 * translated: the eleven `compose_linscp_*` names in `values/strings_compose.xml`, with `cancel`
 * reusing `button_cancel` rather than asking a translator for the word twice.
 *
 * Parity is checked by `scripts/tests/test_linscp_export_strings.py`.
 */
object AndroidLinScpExportStrings {
    fun of(context: Context): LinScpExportStrings {
        val res = context.resources
        return LinScpExportStrings(
            title = res.getString(R.string.compose_linscp_title),
            choicesNote = res.getString(R.string.compose_linscp_choices_note),
            nothingToExport = res.getString(R.string.compose_linscp_nothing),
            plainTextOption = res.getString(R.string.compose_linscp_plain_option),
            plainWarning = res.getString(R.string.compose_linscp_plain_warning),
            plainWriteNote = res.getString(R.string.compose_linscp_plain_write_note),
            encryptedWriteNote = res.getString(R.string.compose_linscp_encrypted_write_note),
            exportPasswordField = res.getString(R.string.compose_linscp_password_field),
            confirmPasswordField = res.getString(R.string.compose_linscp_confirm_field),
            passwordBrokenCharacter = res.getString(R.string.intro_password_invalid_characters),
            working = res.getString(R.string.compose_linscp_working),
            exportAction = res.getString(R.string.compose_linscp_action),
            cancel = res.getString(R.string.button_cancel)
        )
    }
}
