package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared SSHBoss key/session import.
 *
 * [secretLabel] is the field label; a host that asks under another name passes its own translated label.
 *
 * [readFailed] and [saveFailed] are two messages because they are two failures with two remedies, and
 * [readyLine] is a formatter rather than a fixed sentence because the count is the point of it.
 */
data class SshBossImportStrings(
    val title: String = "Import SSHBoss Key/Sessions",
    val secretLabel: String = "Backup password",
    val note: String = "Read a current encrypted SSHBoss backup. Only sessions and SSH keys are imported; host keys, presets, bookmarks and application settings are ignored. The source file remains unchanged.",

    val reading: String = "Reading SSHBoss credentials…",
    val readyLine: (Int) -> String = { count ->
        "$count entries ready. Import merges them into the current vault; identical entries are skipped. " +
            "No current entries are replaced."
    },

    val readFailed: String = "Could not read the file. Check the backup password, format and size. Re-enter the password to retry.",
    val saveFailed: String = "Could not save the selected entries. Check vault capacity and storage, then retry or cancel.",

    val readAction: String = "Read file",
    val importAction: String = "Import",
    val cancel: String = "Cancel"
)
