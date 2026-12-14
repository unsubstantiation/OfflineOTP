package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared SSHBoss key/session import.
 *
 * [secretLabel] is the field label for the common case — a vault password. A host that knows it is asking for
 * something else (a backup password, a base64 sessions key) passes its own already-translated label and this
 * default is unused; the dialog used to hard-code the vault-password wording as a Kotlin default, which is how a
 * host that passed nothing got English.
 *
 * [readFailed] and [saveFailed] are two messages because they are two failures with two remedies, and
 * [readyLine] is a formatter rather than a fixed sentence because the count is the point of it.
 */
data class SshBossImportStrings(
    val title: String = "Import SSHBoss Key/Sessions",
    val secretLabel: String = "Backup password",
    val note: String = "Read a current encrypted SSHBoss backup. Only sessions and SSH keys are imported; host keys, presets, bookmarks and application settings are ignored. The source file remains unchanged.",

    val keySelected: String = "Session master-key file selected.",
    val keyPrompt: String = "Select sessions.key if this session file needs an external master key.",
    val chooseKey: String = "Choose sessions.key",
    val clearKey: String = "Clear key selection",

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
