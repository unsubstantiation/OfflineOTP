package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.EmailDialogStrings

/**
 * The Android face of the shared email dialog wording.
 *
 * `:ui-foundation` cannot see `:ui-model`'s catalogue, so the shared email dialogs declare the
 * messages they need as [EmailDialogStrings] with the English text as the default — the same shape as
 * `UnlockStrings`. This resolves them from the resources, which is where the app's translations live,
 * so the shared editor speaks the user's language instead of the defaults.
 *
 * Six of the fields are existing resources (`button_save`, `button_cancel`, `label_issuer`,
 * `label_label`, `yes`, `no`) rather than copies: a second copy of "Save" is a second translation to
 * keep in step. The rest are `compose_email_*` names in `values/strings_compose.xml`.
 *
 * Parity — every field mapped, every resource present, and each resource's English equal to the
 * default — is checked by `scripts/tests/test_email_dialog_strings.py`.
 */
object AndroidEmailDialogStrings {
    fun of(context: Context): EmailDialogStrings {
        val res = context.resources
        return EmailDialogStrings(
            save = res.getString(R.string.button_save),
            saving = res.getString(R.string.compose_email_saving),
            cancel = res.getString(R.string.button_cancel),

            passwordTitle = res.getString(R.string.compose_email_password_title),
            passwordHint = res.getString(R.string.compose_email_password_hint),
            incomingCredential = res.getString(R.string.compose_email_incoming_credential),
            passwordFailure = res.getString(R.string.compose_email_password_failure),
            outgoingCredential = { number ->
                if (number == 1) res.getString(R.string.compose_email_outgoing_credential_first)
                else res.getString(R.string.compose_email_outgoing_credential, number)
            },

            editTitle = res.getString(R.string.compose_email_edit_title),
            issuer = res.getString(R.string.label_issuer),
            account = res.getString(R.string.label_label),
            passwordField = res.getString(R.string.compose_email_password_field),
            tagsField = res.getString(R.string.compose_email_tags_field),
            artworkLabel = { current -> res.getString(R.string.compose_email_artwork, current) },
            keepCurrent = res.getString(R.string.compose_email_keep_current),
            keepCurrentArtwork = res.getString(R.string.compose_email_keep_current_artwork),
            chooseArtwork = res.getString(R.string.compose_email_choose_artwork),
            incomingAccount = res.getString(R.string.compose_email_incoming_account),
            identityTitle = { number -> res.getString(R.string.compose_email_identity_title, number) },
            manageTags = res.getString(R.string.compose_email_manage_tags),
            viewDetails = res.getString(R.string.compose_email_view_details),
            deleteAction = res.getString(R.string.compose_email_delete_action),
            passwordToken = res.getString(R.string.compose_email_password_token),
            showPassword = res.getString(R.string.compose_email_show_password),
            hidePassword = res.getString(R.string.compose_email_hide_password),
            encryptionField = res.getString(R.string.compose_email_encryption_field),
            protocolField = res.getString(R.string.compose_email_protocol_field),
            yes = res.getString(R.string.yes),
            no = res.getString(R.string.no)
        )
    }
}
