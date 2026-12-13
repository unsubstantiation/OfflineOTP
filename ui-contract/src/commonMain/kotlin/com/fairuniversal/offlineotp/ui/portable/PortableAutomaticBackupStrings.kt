package com.fairuniversal.offlineotp.ui.portable

/**
 * Wording for the automatic-backup settings projection.
 *
 * Every sentence on this screen used to be built inside the surface, in `:ui-contract` — the one layer
 * the prose census does not scan — so a translated host could not exist: the only thing a translation
 * could have been handed was the finished English string. A host now sets
 * [PortableAutomaticBackupSurfaces.strings] and every word below comes from it.
 *
 * The defaults are the English the surface shipped with, so a host that sets nothing renders exactly what
 * it rendered before. [intervalValue] is a formatter rather than a "${'$'}minutes minutes" template, because
 * the two numbers are a policy sentence a language may want to order differently.
 */
data class PortableAutomaticBackupStrings(
    val title: String = "Automatic encrypted backups",
    val overview: String = "Automatic full-file backups or encrypted exports for this unlocked foreground session",
    val detail: String = "Runs after successful vault saves (coalesced), at the selected interval, and on " +
        "request. Configuration and separate backup password are remembered encrypted under the vault key, " +
        "outside preferences. Resumes after unlock/foreground; never while locked. Key/password changes may " +
        "require reconfiguration. Full-file mode copies the saved portable vault unchanged and uses its " +
        "recovery password. Password-encrypted exports remain separate. No OS background scheduling. Writes " +
        "to OfflineOTP-automatic; retention only removes matching files after a successful new backup. Keep a " +
        "separate verified backup.",
    val destination: String = "Destination folder",
    val encryption: String = "Encryption",
    val vaultCopyEncryption: String = "Vault recovery password (file copy)",
    val backupPasswordEncryption: String = "Backup password",
    val policy: String = "Periodic interval / retention",
    val intervalValue: (Long, Long) -> String = { minutes, keep -> "$minutes minutes / $keep files" },
    val backUpNow: String = "Back up now",
    val disableAndForget: String = "Disable and forget saved configuration",
    val chooseFolder: String = "Choose destination folder…",
    val vaultCopyToggle: String = "Full saved vault file copies (no extra encryption layer)",
    val copyInfo: String = "Copies the saved encrypted vault unchanged; recover each copy using the vault " +
        "recovery password at the time. No separate backup password. Migrate a legacy vault in Backups " +
        "first. Does not include preferences or device unlock credentials.",
    val password: String = "Separate backup password",
    val confirmation: String = "Confirm backup password",
    val minutes: String = "Interval minutes (1–1440)",
    val keep: String = "Backups to retain (1–100)",
    val enable: String = "Enable and remember encrypted",
    val forget: String = "Forget saved configuration",
    val done: String = "Done",
    val close: String = "Close",
    val invalidMessage: String = "Check the destination, matching nonempty passwords (exports only), portable-vault migration, interval and retention limits."
)
