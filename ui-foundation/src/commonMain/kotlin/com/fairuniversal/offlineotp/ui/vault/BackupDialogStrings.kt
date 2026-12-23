package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared restore dialogs, resolved by whichever host renders them.
 *
 * Same boundary as [EmailDialogStrings]: `:ui-foundation` may not depend on `:jvm-adapters`, so the
 * messages live beside the dialogs with the English text as the default, and a host with translations
 * resolves them (Android: `AndroidBackupDialogStrings.of(context)`). The defaults are the text these
 * dialogs used to hard-code, so a host without resources — desktop, the previews, the Kotlin/Native
 * host for now — renders exactly what it did before.
 *
 * The backup copy is the part of the UI a translator most needs and the part that reads worst in
 * another language: the legacy-format warning and the plaintext warning are long, normative sentences,
 * and `Backup contains 12 entries.` puts the count inside the sentence. That count is a formatter for
 * the same reason the email section numbers are.
 *
 * The value also covers the first-run flow (`NewVaultRestoreDialog`), which decrypts a backup and gives
 * the new vault its own password: it is the same surface and already receives this value for the format
 * picker, so a second value would only split one screen's wording in two.
 */
data class BackupDialogStrings(
    // The restore editor.
    val restoreTitle: String = "Restore full backup",
    /** Shown when the dialog opened a single file; the format-picker flow uses [decodeSelectedDescription]. */
    val decodeDescription: String = "Open the selected full backup. You will confirm before entries are changed.",
    /** Shown when the dialog also offers the source-format picker. */
    val decodeSelectedDescription: String = "Choose the source format. You will confirm before entries are changed.",
    val vaultCopyPasswordHint: String = "Use the vault recovery password used when this file was copied.",
    val exportPasswordHint: String = "Use the password chosen when exporting this backup. Plaintext andOTP JSON needs no password.",
    val backupPasswordField: String = "Backup password",
    /** @param count the number of entries the decrypted backup holds. */
    val entryCount: (Int) -> String = { count -> "Backup contains $count entries." },
    val decrypting: String = "Decrypting…",
    val restoreFailure: String = "Could not restore the backup. Check the password, file and vault storage, then try again.",
    val openBackup: String = "Open backup",
    val replaceAllEntries: String = "Replace all entries",
    val mergeEntries: String = "Merge entries",
    val cancel: String = "Cancel",

    // The source-format picker shared with the first-run restore.
    val sourceFormatTitle: String = "Backup source format",
    /**
     * The default: the file says which family it belongs to.
     *
     * The two rows below name the families, and naming the wrong one is how a good backup answers
     * "password incorrect": the header is refused before the password is ever used.
     */
    val formatAuto: String = "Detect from the file",
    /** A backup this app made: the saved vault container, or its own encrypted export. */
    val formatCurrent: String = "OfflineOTP backup (current)",
    val formatAndOtp: String = "andOTP portable backup",
    /** @param title the format's own title, so a language can mark the selection differently. */
    val selected: (String) -> String = { title -> "$title — selected" },
    // No encoding picker: the andOTP family has one supported encoding, the 0.6.3+ encrypted backup.
    // The unencrypted and pre-0.6.3 wordings are gone with the options they described.

    // Merge or replace, in both the decoded-preview path and the picker-first path.
    val mergeDisclosure: String = "Merge keeps current entries and adds entries not already present.",
    val mergeSelected: String = "Selected: Merge",
    val merge: String = "Merge",
    val replaceSelected: String = "Selected: Replace all current entries",
    val replaceAllCurrent: String = "Replace all current entries",
    val replaceWarning: String = "Warning: Restore will delete all current entries and replace them with this backup.",

    // The export dialog. `cancel` and `backupPasswordField` are shared with the restore editor above.
    val exportTitle: String = "Export encrypted backup",
    val exportDescription: String = "Protect the full vault with a backup password. It cannot be recovered if forgotten. Existing files will not be overwritten.",
    val fullVaultCopyNote: String = "Full vault copy: copies the saved encrypted vault file unchanged. Recover it using the vault recovery password, not a separate backup password. Includes all saved entries, not device settings or local unlock credentials. Legacy vaults must be migrated first.",
    val saveFullVaultCopy: String = "Save full vault copy",
    val migrateLegacyFirst: String = "Migrate a legacy password vault first",
    val migrateNote: String = "Enter the current vault password. Migration preserves the password and entries, keeps original bytes in the local rollback file, and makes future full-file copies independently recoverable. A device-only vault must first be switched to password authentication and password encryption in Settings. Cancel stops pending work; an atomic promotion already started may finish.",
    val currentRecoveryPassword: String = "Current vault recovery password",
    val migrateAndSave: String = "Migrate and save full vault copy",
    val orSeparateExport: String = "Or create a separate password-encrypted export:",
    val confirmPasswordField: String = "Confirm password",
    val exportWorking: String = "Working… Cancel or lock stops pending work; a file write already started may finish.",
    val exportAction: String = "Export",

    // The picker-first dialog Android shows before its file chooser.
    val modeTitle: String = "Restore backup",
    val modeBody: String = "Choose how to restore, then select a backup file. Nothing changes until the backup has been decrypted and validated.",
    val chooseToReplace: String = "Choose backup to replace entries",
    val chooseToMerge: String = "Choose backup to merge",

    // The first-run restore, which decrypts a backup and protects the new vault with a new password.
    // It shares [backupPasswordField] and [cancel] with the restore editor above.
    val newVaultTitle: String = "Restore a vault from backup",
    val newVaultNote: String = "Choose a full backup, enter its backup password, then choose a new password for this machine's vault. This restores all backup entries into a new vault; no merge choice is needed.",
    val chooseFullBackup: String = "Choose full backup…",
    val noBackupSelected: String = "No backup selected",
    /** Shown in place of the picked backup's file name on a host whose picker reports none. */
    val selectedBackupName: String = "Selected encrypted backup",
    val newVaultPasswordField: String = "New vault password",
    val confirmNewVaultPasswordField: String = "Confirm new vault password",
    val newVaultRestore: String = "Restore",
    val restoring: String = "Restoring…"
)
