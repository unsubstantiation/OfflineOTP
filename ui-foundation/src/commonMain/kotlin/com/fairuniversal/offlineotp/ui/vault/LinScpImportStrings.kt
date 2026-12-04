package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared LinSCP key/session import.
 *
 * `secretLabel` is *not* here: the host knows what it is asking for (a vault password on one path, a backup
 * password or a base64 key on another) and passes its own, already-translated label. Everything the dialog
 * decides for itself is in this value.
 *
 * [readFailed] and [saveFailed] are two messages because they are two failures with two remedies, and
 * [readyLine] is a formatter rather than a fixed sentence because the count is the point of it.
 */
data class LinScpImportStrings(
    val title: String = "Import LinSCP Key/Sessions",
    val note: String = "Read an encrypted vault, backup bundle or sessions.ini (maximum 16 MiB). Source and key files remain unchanged.",

    val keySelected: String = "Session master-key file selected.",
    val keyPrompt: String = "Select sessions.key if this session file needs an external master key.",
    val chooseKey: String = "Choose sessions.key",
    val clearKey: String = "Clear key selection",

    val reading: String = "Reading LinSCP credentials…",
    val readyLine: (Int) -> String = { count ->
        "$count entries ready. Import merges them into the current vault; identical entries are skipped. " +
            "No current entries are replaced."
    },

    val readFailed: String = "Could not read the file. Check the password, key file, format and size. Re-enter the password to retry.",
    val saveFailed: String = "Could not save the selected entries. Check vault capacity and storage, then retry or cancel.",

    val readAction: String = "Read file",
    val importAction: String = "Import",
    val cancel: String = "Cancel"
)
