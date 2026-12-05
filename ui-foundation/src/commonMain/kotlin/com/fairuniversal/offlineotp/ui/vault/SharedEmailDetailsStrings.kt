package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds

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
 * [warning] is the paragraph above the rows. It is a member of this value rather than a literal in the dialog
 * because it is the same paragraph in all five email editors; the default is still
 * `PortableInputBounds.EMAIL_EDIT_WARNING`, so a host without resources renders exactly what it did before.
 */
data class SharedEmailDetailsStrings(
    val title: String = "Email connection details",
    val unavailable: String = "Could not read the email account details.",
    val editSettings: String = "Edit connection settings",
    val changePasswords: String = "Change passwords / tokens",
    val showSecrets: String = "Show passwords",
    val hideSecrets: String = "Hide passwords",
    val close: String = "Close",
    val warning: String = PortableInputBounds.EMAIL_EDIT_WARNING
)
