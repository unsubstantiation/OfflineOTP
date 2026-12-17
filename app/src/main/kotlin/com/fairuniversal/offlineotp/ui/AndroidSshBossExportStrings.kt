package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.SshBossExportStrings

/**
 * The Android face of the shared SSHBoss export prompt.
 *
 * the shared vault view host opens `SshBossExportDialog` from the SSH entry editor, so every message on it is
 * translated: the eleven `compose_sshboss_*` names in `values/strings_compose.xml`, with `cancel`
 * reusing `button_cancel` rather than asking a translator for the word twice.
 *
 * Parity is checked by `scripts/tests/test_sshboss_export_strings.py`.
 */
object AndroidSshBossExportStrings {
    fun of(context: Context): SshBossExportStrings {
        val res = context.resources
        return SshBossExportStrings(
            title = res.getString(R.string.compose_sshboss_title),
            choicesNote = res.getString(R.string.compose_sshboss_choices_note),
            nothingToExport = res.getString(R.string.compose_sshboss_nothing),
            plainTextOption = res.getString(R.string.compose_sshboss_plain_option),
            plainWarning = res.getString(R.string.compose_sshboss_plain_warning),
            plainWriteNote = res.getString(R.string.compose_sshboss_plain_write_note),
            encryptedWriteNote = res.getString(R.string.compose_sshboss_encrypted_write_note),
            exportPasswordField = res.getString(R.string.compose_sshboss_password_field),
            confirmPasswordField = res.getString(R.string.compose_sshboss_confirm_field),
            passwordBrokenCharacter = res.getString(R.string.intro_password_invalid_characters),
            working = res.getString(R.string.compose_sshboss_working),
            exportAction = res.getString(R.string.compose_sshboss_action),
            cancel = res.getString(R.string.button_cancel)
        )
    }
}
