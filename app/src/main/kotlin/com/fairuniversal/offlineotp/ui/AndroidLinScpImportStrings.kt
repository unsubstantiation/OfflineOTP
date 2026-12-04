package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.LinScpImportStrings

/**
 * The Android face of the shared LinSCP key/session import.
 *
 * `VaultComposeView` opens the dialog for both the read step and the choice step, so all thirteen messages
 * are translated: `compose_lin_scp_import_*` in `values/strings_compose.xml`. The field label is not here —
 * the host passes its own, because it knows whether it is asking for a vault password, a backup password or
 * a base64 key, and `MainActivity` already resolves that label from a string resource.
 *
 * Parity is checked by `scripts/tests/test_lin_scp_import_strings.py`.
 */
object AndroidLinScpImportStrings {
    fun of(context: Context): LinScpImportStrings {
        val res = context.resources
        return LinScpImportStrings(
            title = res.getString(R.string.compose_lin_scp_import_title),
            note = res.getString(R.string.compose_lin_scp_import_note),
            keySelected = res.getString(R.string.compose_lin_scp_import_key_selected),
            keyPrompt = res.getString(R.string.compose_lin_scp_import_key_prompt),
            chooseKey = res.getString(R.string.compose_lin_scp_import_choose_key),
            clearKey = res.getString(R.string.compose_lin_scp_import_clear_key),
            reading = res.getString(R.string.compose_lin_scp_import_reading),
            readyLine = { count -> res.getString(R.string.compose_lin_scp_import_ready, count) },
            readFailed = res.getString(R.string.compose_lin_scp_import_read_failed),
            saveFailed = res.getString(R.string.compose_lin_scp_import_save_failed),
            readAction = res.getString(R.string.compose_lin_scp_import_read_action),
            importAction = res.getString(R.string.compose_lin_scp_import_import_action),
            cancel = res.getString(R.string.compose_cancel)
        )
    }
}
