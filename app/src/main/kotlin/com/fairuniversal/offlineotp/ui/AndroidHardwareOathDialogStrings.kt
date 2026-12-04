package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.HardwareOathDialogStrings

/**
 * The Android face of the OATH security-key dialogs.
 *
 * Android shows the delete and rename confirmations (`HardwareKeyActivity` → the two Compose host
 * views); the account list itself is opened by the desktop only. All fields are mapped anyway: the
 * parity guard requires the value and its face to agree field for field, and the day Android opens the
 * list it needs no new mapping.
 *
 * `cancel` reuses the app's `button_cancel`; the rest are `compose_oath_*` in
 * `values/strings_compose.xml`. Two messages embed the account label and carry `%1$s`.
 */
object AndroidHardwareOathDialogStrings {
    fun of(context: Context): HardwareOathDialogStrings {
        val res = context.resources
        return HardwareOathDialogStrings(
            title = res.getString(R.string.compose_oath_title),
            introNote = res.getString(R.string.compose_oath_intro_note),
            passwordField = res.getString(R.string.compose_oath_password_field),
            waiting = res.getString(R.string.compose_oath_waiting),
            hiddenOrExpired = res.getString(R.string.compose_oath_hidden_or_expired),
            copyCode = res.getString(R.string.compose_oath_copy_code),
            advanceHotp = res.getString(R.string.compose_oath_advance_hotp),
            calculate = res.getString(R.string.compose_oath_calculate),
            renameAccount = res.getString(R.string.compose_oath_rename_account),
            deleteAccount = res.getString(R.string.compose_oath_delete_account),
            readRefresh = res.getString(R.string.compose_oath_read_refresh),
            close = res.getString(R.string.compose_close_tools),

            deleteTitle = res.getString(R.string.compose_oath_delete_title),
            deleteNote = { label -> res.getString(R.string.compose_oath_delete_note, label) },
            deletePasswordField = res.getString(R.string.compose_oath_delete_password_field),
            deleteConfirmField = res.getString(R.string.compose_oath_delete_confirm_field),
            deleteAction = res.getString(R.string.compose_oath_delete_action),

            renameTitle = res.getString(R.string.compose_oath_rename_title),
            renameNote = { label -> res.getString(R.string.compose_oath_rename_note, label) },
            newIssuerField = res.getString(R.string.compose_oath_new_issuer_field),
            newNameField = res.getString(R.string.compose_oath_new_name_field),
            renamePasswordField = res.getString(R.string.compose_oath_rename_password_field),
            renameConfirmField = res.getString(R.string.compose_oath_rename_confirm_field),
            renameAction = res.getString(R.string.compose_oath_rename_action),

            cancel = res.getString(R.string.button_cancel)
        )
    }
}
