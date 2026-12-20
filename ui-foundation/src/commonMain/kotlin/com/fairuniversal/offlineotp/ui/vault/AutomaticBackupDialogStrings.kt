package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the automatic-backup dialog.
 *
 * Same rule as the other shared wording values: `:ui-foundation` may not depend on `:jvm-adapters`, so the
 * messages sit beside the dialog with the English text as the default, and a host that has translations
 * resolves them. Desktop and portable/Apple use the same leaf through AutomaticBackupSurface;
 * the portable adapter maps its localized catalogue explicitly. Android's OS-backed backup policy
 * remains a distinct platform capability, not this unlocked-session scheduling form.
 *
 * Three messages carry a value: the encryption kind, the destination and the interval line. The interval
 * sentence is the reason they are formatters — `Retain up to 12 automatic backups` puts two numbers in
 * fixed English positions, and a translation may not want them there.
 */
data class AutomaticBackupDialogStrings(
    val title: String = "Automatic backups and exports",
    val policyNote: String = "Runs after successful vault saves (coalesced), at the selected interval, and on request while this vault is unlocked. The configuration, including the password, is remembered encrypted under this vault's key, outside portable preferences, and resumes after unlock. Vault key/password changes may require reconfiguration. No locked-vault or OS background scheduling.",
    val destinationNote: String = "Writes to an OfflineOTP-automatic subfolder. Retention removes only matching automatic-backup files, after a successful new write. Keep a separate verified backup. Disabling does not delete backups.",
    val folderField: String = "Existing private destination folder",
    val useSeparateExport: String = "Use a separately encrypted export instead",
    val useFullVaultCopies: String = "Use full vault file copies instead",
    val vaultCopyNote: String = "Copies the saved self-contained encrypted vault unchanged. No extra backup password, recipients, serialization or encryption layer. Recover copies with the vault recovery password used when each copy was made. Migrate legacy vaults in Backups first. Includes entries, not preferences or device unlock credentials.",
    val passwordField: String = "Separate backup password",
    val confirmPasswordField: String = "Confirm backup password",
    val intervalField: String = "Interval minutes (1–1440)",
    val retentionField: String = "Backups to retain (1–100)",
    val invalidMessage: String = "Check the destination, matching nonempty passwords (exports only), portable-vault migration, interval and retention limits.",
    /** @param kind one of [encryptionVaultCopy] / [encryptionPassword]. */
    val encryptionLine: (String) -> String = { kind -> "Encryption: $kind" },
    val encryptionVaultCopy: String = "vault recovery password (exact file copy)",
    val encryptionPassword: String = "backup password",
    val destinationLine: (String) -> String = { folder -> "Destination: $folder" },
    /** @param minutes the chosen interval, @param retention how many backups are kept. */
    val intervalLine: (Int, Int) -> String = { minutes, retention ->
        "Periodic interval: $minutes minutes. Retain up to $retention automatic backups."
    },
    val backUpNow: String = "Back up now",
    val disableAndForget: String = "Disable and forget saved configuration",
    val enableAndRemember: String = "Enable and remember encrypted",
    val close: String = "Close",
    val chooseDestination: String = "Choose destination folder…"
)
