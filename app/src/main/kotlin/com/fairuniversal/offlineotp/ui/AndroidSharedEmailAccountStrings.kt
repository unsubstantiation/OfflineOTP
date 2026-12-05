package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.ui.vault.SharedEmailAccountStrings

/**
 * The Android face of the shared ephemeral email-account form.
 *
 * `VaultComposeView` opens it through the `:ui` adapter `EmailEntryDialog`, so the whole form is
 * translated: `compose_email_account_*` for what this form alone says, plus names that already existed for
 * the email settings and details dialogs where the English is identical (`compose_email_tags_field`,
 * `compose_email_artwork`, `compose_email_keep_current`, `compose_email_keep_current_artwork`,
 * `compose_email_choose_artwork`, `compose_email_saving`) and the long-standing `button_save` / `compose_cancel`
 * for the buttons. None of them needed new translation work.
 *
 * The password labels are pairs, not a label plus a suffix: in edit mode the field means "blank keeps
 * stored", and a language that cannot append a parenthetical needs its own sentence.
 *
 * Parity is checked by `scripts/tests/test_shared_email_account_strings.py`.
 */
object AndroidSharedEmailAccountStrings {
    fun of(context: Context): SharedEmailAccountStrings {
        val res = context.resources
        return SharedEmailAccountStrings(
            addTitle = res.getString(R.string.compose_email_account_title_add),
            editTitle = res.getString(R.string.compose_email_account_title_edit),
            switchManual = res.getString(R.string.compose_email_account_switch_manual),
            switchPassword = res.getString(R.string.compose_email_account_switch_password),
            switchUriImport = res.getString(R.string.compose_email_account_switch_uri),
            nameField = res.getString(R.string.compose_email_account_name),
            addressField = res.getString(R.string.compose_email_account_address),
            protocolField = res.getString(R.string.compose_email_account_protocol),
            incomingHost = res.getString(R.string.compose_email_account_incoming_host),
            incomingPort = res.getString(R.string.compose_email_account_incoming_port),
            incomingAuth = res.getString(R.string.compose_email_account_incoming_auth),
            incomingUser = res.getString(R.string.compose_email_account_incoming_user),
            incomingPassword = res.getString(R.string.compose_email_account_incoming_password),
            incomingPasswordStored = res.getString(R.string.compose_email_account_incoming_password_stored),
            outgoingHost = res.getString(R.string.compose_email_account_outgoing_host),
            outgoingPort = res.getString(R.string.compose_email_account_outgoing_port),
            outgoingAuth = res.getString(R.string.compose_email_account_outgoing_auth),
            outgoingUser = res.getString(R.string.compose_email_account_outgoing_user),
            outgoingPassword = res.getString(R.string.compose_email_account_outgoing_password),
            outgoingPasswordStored = res.getString(R.string.compose_email_account_outgoing_password_stored),
            tagsField = res.getString(R.string.compose_email_tags_field),
            sectionIncoming = res.getString(R.string.compose_email_account_section_incoming),
            sectionOutgoing = res.getString(R.string.compose_email_account_section_outgoing),
            encryptionLine = { section -> res.getString(R.string.compose_email_account_encryption, section) },
            artworkLine = { current -> res.getString(R.string.compose_email_artwork, current) },
            keepCurrent = res.getString(R.string.compose_email_keep_current),
            keepCurrentArtwork = res.getString(R.string.compose_email_keep_current_artwork),
            automatic = res.getString(R.string.compose_email_account_automatic),
            chooseArtwork = res.getString(R.string.compose_email_choose_artwork),
            save = res.getString(R.string.button_save),
            saving = res.getString(R.string.compose_email_saving),
            cancel = res.getString(R.string.compose_cancel),
            warning = res.getString(R.string.compose_email_edit_warning),
            choiceLine = { label, shown -> res.getString(R.string.compose_email_choice_line, label, shown) },
            unknownChoice = { raw -> res.getString(R.string.compose_email_unknown_choice, raw) },
            noneUnencrypted = res.getString(R.string.compose_email_none_unencrypted)
        )
    }
}
