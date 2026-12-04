package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared browser/password-file import.
 *
 * `PasswordImportComposeView` opens this on Android, so every message is translated:
 * `compose_password_import_*`, with the buttons reusing `compose_cancel`.
 *
 * The two modes are four fields, not two plus a "Selected: " prefix. A translator may need a different
 * word order for the selected state ("Ausgewählt: …" keeps the prefix, but a language that marks selection
 * with a suffix or a case change cannot), and gluing an English prefix onto a translated noun is exactly
 * the failure this migration exists to prevent. [modesNote] explains what the archive mode *stores*, which
 * is the part a user gets wrong.
 */
data class SharedPasswordImportStrings(
    val title: String = "Import password file",
    val note: String = "Browser export files contain plaintext passwords. Importing does not delete or protect the source file. Maximum file size: 4 MiB.",

    val individual: String = "Individual credentials",
    val individualSelected: String = "Selected: Individual credentials",
    val archive: String = "Keep original file",
    val archiveSelected: String = "Selected: Keep original file",
    val modesNote: String = "Keep original file stores its bytes as one encrypted vault entry, not editable individual passwords.",

    val reading: String = "Reading password file…",
    val readyLine: (Int) -> String = { count ->
        "$count items ready. Import merges them into the current vault; identical entries are skipped. " +
            "No current entries will be replaced."
    },
    val failure: String = "Could not import the file. Check the format, file size, vault capacity and storage, then retry.",

    val readAction: String = "Read file",
    val importAction: String = "Import",
    val cancel: String = "Cancel"
)
