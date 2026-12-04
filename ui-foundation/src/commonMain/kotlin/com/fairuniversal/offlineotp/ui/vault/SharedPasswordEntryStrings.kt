package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared password / archive entry form.
 *
 * Same rule as the other shared wording values: `:ui-foundation` may not depend on `:ui-model`, so the
 * messages sit beside the dialog with the English text as the default, and a host that has translations
 * resolves them. Android does not render this form — it has its own entry screens — so the desktop (no
 * resource bundle) and the Kotlin/Native host render the defaults today; the value exists so the form is
 * ready for a face at the iOS cutover and so the module keeps one rule instead of one per dialog.
 *
 * Three members are formatters: [archiveSize] puts a byte count inside a sentence, [secretFieldLabel]
 * appends a parenthetical to a column name the vault stores, and [artworkLine] prefixes a summary that
 * is itself translated ([keepCurrent] / [automaticFromIssuer]).
 */
data class SharedPasswordEntryStrings(
    // Titles: the form is one composable serving add, password edit and archive edit.
    val addTitle: String = "Add password",
    val editTitle: String = "Edit password",
    val editArchiveTitle: String = "Edit password archive",

    // The create-mode switch links to the other entry forms.
    val switchToManual: String = "OTP, note, or key",
    val switchToEmail: String = "Email account",
    val switchToUriImport: String = "Import otpauth:// link",

    // Fields.
    val issuerField: String = "Title / Issuer (optional)",
    val urlField: String = "URL",
    val usernameField: String = "Username",
    val passwordField: String = "Password",
    val noteField: String = "Note (optional)",
    val issuerOnlyField: String = "Issuer",
    val accountField: String = "Account",
    val tagsField: String = "Tags (one per line)",

    val showPassword: String = "Show password",
    val hidePassword: String = "Hide password",

    // Edit-mode notes: a stored password is never preloaded, so the fields say what blank means.
    val blankFieldsNote: String = "Leave password fields blank to keep stored values.",
    val keepBlankNote: String = "Leave password blank to keep it. Other stored columns, including notes and GUIDs, are preserved.",
    val passwordKeepBlankField: String = "Password (blank keeps stored value)",

    /** @param name the column name the vault stores, which is data and is not itself translated. */
    val secretFieldLabel: (String) -> String = { name -> "$name (blank keeps stored value)" },
    /** @param bytes the decrypted archive size. */
    val archiveSize: (Int) -> String = { bytes -> "Archive size: $bytes bytes" },

    // Artwork row.
    val keepCurrent: String = "Keep current",
    val automaticFromIssuer: String = "Automatic from issuer",
    val keepCurrentArtwork: String = "Keep current artwork",
    /** @param summary either [keepCurrent] / [automaticFromIssuer] / [keepCurrentArtwork] or a chosen name. */
    val artworkLine: (String) -> String = { summary -> "Artwork: $summary" },
    val chooseArtwork: String = "Choose artwork",

    // Edit-mode actions on the stored entry.
    val manageTags: String = "Manage tags",
    val viewDetails: String = "View details",
    val exportArchive: String = "Export archive",
    val delete: String = "Delete",

    // Status and buttons.
    val saving: String = "Saving…",
    val updateFailed: String = "Could not update the password entry. Check the fields and vault storage. Re-enter any new password to retry.",
    val addFailed: String = "Could not add the password entry. Check the fields and vault storage. Re-enter the password to retry.",
    val save: String = "Save",
    val add: String = "Add",
    val cancel: String = "Cancel"
)
