package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.PasswordChangeStrings

/**
 * The Android face of the shared vault-password change.
 *
 * `PasswordChangeComposeView` opens it from the vault, on the re-encrypt path
 * (`requiresUnlock = false`), so all twelve messages are translated:
 * `compose_password_change_*`, with the button reusing `compose_cancel`.
 *
 * The two mode pairs are mapped even though Android only ever renders the `rekey` branch: the dialog is
 * shared with the desktop and Kotlin/Native hosts, which do lock the vault, and a face that mapped only the
 * branch Android happens to use would break the day one of them is wired to it.
 *
 * Parity is checked by `scripts/tests/test_password_change_strings.py`.
 */
object AndroidPasswordChangeStrings {
    fun of(context: Context): PasswordChangeStrings {
        val res = context.resources
        return PasswordChangeStrings(
            title = res.getString(R.string.compose_password_change_title),
            noteLocked = res.getString(R.string.compose_password_change_note_locked),
            noteRekey = res.getString(R.string.compose_password_change_note_rekey),
            busy = res.getString(R.string.compose_password_change_busy),
            currentField = res.getString(R.string.compose_password_change_current),
            nextField = res.getString(R.string.compose_password_change_next),
            confirmField = res.getString(R.string.compose_password_change_confirm),
            invalid = res.getString(R.string.compose_password_change_invalid),
            doneUnlock = res.getString(R.string.compose_password_change_done_unlock),
            done = res.getString(R.string.compose_password_change_done),
            submitLocked = res.getString(R.string.compose_password_change_submit_locked),
            submit = res.getString(R.string.compose_password_change_submit),
            cancel = res.getString(R.string.compose_cancel)
        )
    }
}
