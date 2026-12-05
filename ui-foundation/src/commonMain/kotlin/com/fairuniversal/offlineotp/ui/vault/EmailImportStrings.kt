package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared FairEmail backup import.
 *
 * `EmailImportPasswordComposeView` opens this on Android, so every message is translated:
 * `compose_email_import_*`, with the button reusing `compose_cancel`.
 *
 * [readyLine] is a formatter because the account count is the point of the sentence, and [failure] is one
 * message rather than four: the remedies are a list inside it, and a host cannot show three quarters of a
 * remedy.
 */
data class EmailImportStrings(
    val title: String = "Import FairEmail backup",
    val note: String = "Import accounts and their SMTP identities from a FairEmail JSON, gzip or encrypted backup. The source file is not changed or deleted. Maximum file size: 8 MiB.",
    val passwordField: String = "Backup password (blank for unencrypted files)",
    val reading: String = "Reading FairEmail backup…",
    val readyLine: (Int) -> String = { count ->
        "$count accounts ready. Import merges them into this vault, skipping identical accounts. " +
            "Current entries are not replaced."
    },
    val failure: String = "Could not import the backup. Check the password, format, file size, vault capacity and storage. Re-enter the password to retry.",
    val readAction: String = "Read backup",
    val importAction: String = "Import",
    val cancel: String = "Cancel"
)
