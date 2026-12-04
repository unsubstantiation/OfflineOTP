package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared read-only FairEmail connection details dialog.
 *
 * [showSecrets] and [hideSecrets] are two messages, not one label the code flips: "Show passwords" and
 * "Hide passwords" are different sentences, and the old code chose between two English literals inline in the
 * button. A language may want a different verb, a different noun, or a different word order for each.
 *
 * [close] is a dismiss verb, not a cancel: the dialog shows details the user cannot edit here and closing it
 * discards nothing. It shares the generic `compose_close` key with the artwork picker rather than getting a
 * dialog-specific copy of the same word.
 *
 * The warning above the rows is not here: all five email dialogs render
 * `PortableInputBounds.EMAIL_EDIT_WARNING`, a shared constant that still needs its own slice.
 */
data class SharedEmailDetailsStrings(
    val title: String = "Email connection details",
    val unavailable: String = "Could not read the email account details.",
    val editSettings: String = "Edit connection settings",
    val changePasswords: String = "Change passwords / tokens",
    val showSecrets: String = "Show passwords",
    val hideSecrets: String = "Hide passwords",
    val close: String = "Close"
)
