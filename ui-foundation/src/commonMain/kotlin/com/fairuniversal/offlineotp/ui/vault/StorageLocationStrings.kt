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
data class StorageLocationStrings(
    val title: String = "Portable storage location",
    val currentDirectoryLabel: String = "Current data directory (opened at startup)",
    val filenamesLabel: String = "Managed filenames (not all files necessarily exist)",
    val guidance: List<String> = DEFAULT_STORAGE_LOCATION_GUIDANCE,
    val close: String = "Close"
)
