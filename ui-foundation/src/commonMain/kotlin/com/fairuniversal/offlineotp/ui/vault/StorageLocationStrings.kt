package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared "where does this vault live" dialog.
 *
 * Three hosts answer this question very differently, and each answer is *correct for its platform*:
 *
 * | host | where the files are | what the guidance says |
 * | --- | --- | --- |
 * | desktop | a portable folder | `DEFAULT_STORAGE_LOCATION_GUIDANCE`: relocating a folder, `-Dofflineotp.home` |
 * | Android | private app storage | an app data directory and "use password-encrypted backups to move" |
 * | iOS | a sandbox container | a container, plus "use backups to move to another device" |
 *
 * So [title] and [guidance] stay overridable, and [guidance] falls back to the shared portable-folder text.
 * The two label members were hardcoded here and had no resource on Android at all, so a localized device showed
 * translated guidance paragraphs under an English heading ("Current data directory (opened at startup)").
 */
/**
 * The three paragraphs a portable install shows when it has no host-supplied guidance. They live here rather than in
 * the dialog because they are this value's default: the desktop paragraphs, the portable-folder ones and the
 * host-specific text are one list with one English source (same move as `SSHBOSS_PLAIN_WARNING` in chunk 10ai).
 */
val DEFAULT_STORAGE_LOCATION_GUIDANCE = listOf(
    "The data folder contains the encrypted vault and backup, preferences, and any hardware-unlock record. Keep the folder private. External exports may contain plaintext secrets and are not listed here.",
    "To relocate: close all OfflineOTP instances, keep a separate verified backup, and copy the entire portable installation or data folder to the intended location. Do not move or replace an active vault, and do not open two clients against the same data directory.",
    "For a custom location, set -Dofflineotp.home=<program-folder> or OFFLINEOTP_HOME before launch. The data subfolder is appended automatically; do not point these at the data subfolder itself. The system property takes precedence. Restart to apply changes. This dialog does not move files or change configuration."
)

data class StorageLocationStrings(
    val title: String = "Portable storage location",
    val currentDirectoryLabel: String = "Current data directory (opened at startup)",
    val filenamesLabel: String = "Managed filenames (not all files necessarily exist)",
    val guidance: List<String> = DEFAULT_STORAGE_LOCATION_GUIDANCE,
    val close: String = "Close"
)
