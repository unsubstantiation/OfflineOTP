package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared searchable artwork picker.
 *
 * The picker appears inside three other dialogs (the manual entry form, the password form and the two email
 * forms) as well as standing alone, so [title], [automatic] and [close] are nullable parameters on the dialog:
 * a host that embeds it says "Keep current artwork" where a standalone picker says "Automatic (from issuer)".
 *
 * [selectedName] is a formatter rather than a suffix glued onto the name: "(selected)" is a marker some
 * languages put before the noun, some after, and some express with a different word entirely.
 */
data class SharedThumbnailPickerStrings(
    val title: String = "Choose artwork",
    val searchField: String = "Search artwork",
    val automatic: String = "Automatic (from issuer)",
    val keepCurrentArtwork: String = "Keep current artwork",
    val defaultNote: String = "Default uses a letter tile.",
    val noMatch: String = "No matching artwork",
    val selectedName: (String) -> String = { name -> "$name (selected)" },
    val backAction: String = "Back without changing artwork",
    val close: String = "Close",
    val saving: String = "Saving…"
)
