package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared email dialogs, resolved by whichever host renders them.
 *
 * `:ui-foundation` may not depend on `:ui-model` — it is the native-exportable presentation layer,
 * and that boundary is what keeps it buildable for iOS — so `VaultStrings` is out of reach here. The
 * messages this module needs are therefore declared next to the dialogs, with the English text as the
 * default, exactly as [com.fairuniversal.offlineotp.ui.unlock.UnlockStrings] does. A host with
 * translations resolves them (Android: `AndroidEmailDialogStrings.of(context)`, from the resources);
 * a host without them keeps these defaults, which are the text the dialogs used to hard-code.
 *
 * The three formatters carry the part that varies, so a language can put the number where it belongs
 * instead of inheriting an English shape: `Outgoing #2 password / token` is not a pattern every
 * language shares.
 */
data class EmailDialogStrings(
    val save: String = "Save",
    val saving: String = "Saving…",
    val cancel: String = "Cancel",

    val passwordTitle: String = "Change email passwords / tokens",
    val passwordHint: String = "Leave a field blank to keep its stored credential.",
    val incomingCredential: String = "Incoming password / token",
    val passwordFailure: String = "Could not save email credentials. Original entry retained; re-enter changes to retry.",
    /** @param number the identity's 1-based number; the first identity has no `#` in English. */
    val outgoingCredential: (Int) -> String = { number ->
        if (number == 1) "Outgoing password / token" else "Outgoing #$number password / token"
    },

    val editTitle: String = "Edit email entry",
    val issuer: String = "Issuer",
    val account: String = "Account",
    val passwordField: String = "Password",
    val tagsField: String = "Tags (one per line)",
    val artworkLabel: (String) -> String = { current -> "Artwork: $current" },
    val keepCurrent: String = "Keep current",
    val keepCurrentArtwork: String = "Keep current artwork",
    val chooseArtwork: String = "Choose artwork",
    val incomingAccount: String = "Incoming account",
    val identityTitle: (Int) -> String = { number -> "SMTP identity #$number" },
    val manageTags: String = "Manage tags",
    val viewDetails: String = "View details",
    val deleteAction: String = "Delete",
    val passwordToken: String = "Password / token",
    val showPassword: String = "Show password",
    val hidePassword: String = "Hide password",
    val encryptionField: String = "Encryption",
    val protocolField: String = "Protocol",
    val yes: String = "Yes",
    val no: String = "No"
)
