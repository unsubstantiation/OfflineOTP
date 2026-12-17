package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.SshBossImportStrings

/**
 * The Android face of the shared SSHBoss key/session import.
 *
 * the shared vault view host opens the dialog for both the read step and the choice step, so all fourteen messages
 * are translated: `compose_sshboss_import_*` in `values/strings_compose.xml`. The field label is the common
 * case — a vault password — and a host that asks for something else passes its own, because it knows whether
 * it wants a backup password or a base64 key.
 *
 * Parity is checked by `scripts/tests/test_sshboss_import_strings.py`.
 */
object AndroidSshBossImportStrings {
    fun of(context: Context): SshBossImportStrings {
        val res = context.resources
        return SshBossImportStrings(
            title = res.getString(R.string.compose_sshboss_import_title),
            secretLabel = res.getString(R.string.compose_sshboss_import_secret_label),
            note = res.getString(R.string.compose_sshboss_import_note),
            keySelected = res.getString(R.string.compose_sshboss_import_key_selected),
            keyPrompt = res.getString(R.string.compose_sshboss_import_key_prompt),
            chooseKey = res.getString(R.string.compose_sshboss_import_choose_key),
            clearKey = res.getString(R.string.compose_sshboss_import_clear_key),
            reading = res.getString(R.string.compose_sshboss_import_reading),
            readyLine = { count -> res.getString(R.string.compose_sshboss_import_ready, count) },
            readFailed = res.getString(R.string.compose_sshboss_import_read_failed),
            saveFailed = res.getString(R.string.compose_sshboss_import_save_failed),
            readAction = res.getString(R.string.compose_sshboss_import_read_action),
            importAction = res.getString(R.string.compose_sshboss_import_import_action),
            cancel = res.getString(R.string.compose_cancel)
        )
    }
}
