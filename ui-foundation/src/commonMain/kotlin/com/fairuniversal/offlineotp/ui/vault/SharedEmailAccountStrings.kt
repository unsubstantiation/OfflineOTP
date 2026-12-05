package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds

/**
 * Wording for the shared ephemeral email-account form.
 *
 * This dialog holds the most words of any in the migration — four mode switches, sixteen field labels, the
 * artwork trio and the buttons — so a few decisions are worth recording:
 *
 * * the password labels are **pairs**, not a label plus an English " (blank keeps stored)" suffix. In edit
 *   mode the field means something different, and a language that cannot append a parenthetical to a label
 *   (or that needs different punctuation) must be able to say it its own way;
 * * [encryptionLine] takes the section name, so "Incoming encryption" and "Outgoing encryption" share one
 *   pattern instead of two hard-coded compounds — a translator sets the order once;
 * * [artworkLine] is a formatter for the same reason, and [keepCurrent]/[automatic] stay separate because
 *   they mean different things: "keep the stored thumbnail" versus "pick one from the issuer";
 * * [emailEditWarning] is *not* here: it comes from `PortableInputBounds`, the same portable constant the
 *   desktop and iOS hosts already read, and duplicating it would let the two drift.
 */
data class SharedEmailAccountStrings(
    val addTitle: String = "Add email account",
    val editTitle: String = "Edit email account",

    val switchManual: String = "OTP, note, or key",
    val switchPassword: String = "Website password",
    val switchUriImport: String = "Import otpauth:// link",

    val nameField: String = "Account name (optional)",
    val addressField: String = "Email address",
    val protocolField: String = "Incoming protocol",

    val incomingHost: String = "Incoming host",
    val incomingPort: String = "Incoming port (1–65535)",
    val incomingAuth: String = "Incoming authentication type (FairEmail numeric ID)",
    val incomingUser: String = "Incoming username",
    val incomingPassword: String = "Incoming password",
    val incomingPasswordStored: String = "Incoming password (blank keeps stored)",

    val outgoingHost: String = "Outgoing SMTP host",
    val outgoingPort: String = "Outgoing port (1–65535)",
    val outgoingAuth: String = "Outgoing authentication type (FairEmail numeric ID)",
    val outgoingUser: String = "Outgoing username",
    val outgoingPassword: String = "Outgoing password",
    val outgoingPasswordStored: String = "Outgoing password (blank keeps stored)",

    val tagsField: String = "Tags (one per line)",

    val sectionIncoming: String = "Incoming",
    val sectionOutgoing: String = "Outgoing",
    val encryptionLine: (String) -> String = { section -> "$section encryption" },

    val artworkLine: (String) -> String = { current -> "Artwork: $current" },
    val keepCurrent: String = "Keep current",
    val keepCurrentArtwork: String = "Keep current artwork",
    val automatic: String = "Automatic from issuer",
    val chooseArtwork: String = "Choose artwork",

    val save: String = "Save",
    val saving: String = "Saving…",
    val cancel: String = "Cancel",

    /** The same edit warning the other four email dialogs show; one sentence, one resource. */
    val warning: String = PortableInputBounds.EMAIL_EDIT_WARNING,

    val choiceLine: (String, String) -> String = { label, shown -> "$label: $shown" },
    val unknownChoice: (String) -> String = { raw -> "Unknown ($raw)" },
    val noneUnencrypted: String = "None (unencrypted)"
)
