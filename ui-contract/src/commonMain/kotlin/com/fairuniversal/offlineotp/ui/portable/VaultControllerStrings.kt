package com.fairuniversal.offlineotp.ui.portable

/**
 * Every status message the controller hands back to a host, in one value.
 *
 * These were the last finished English sentences in `:ui-contract` that no host could substitute: each
 * one is produced deep inside [PortableVaultController] and carried out in a completion
 * (`PortableSubmitCompletion.message`, `PortablePreferenceCompletion.message`, …) or in
 * `submitError`, so a translation had nothing to take hold of beyond the string itself.
 *
 * A host assigns [PortableVaultController.strings]; the defaults are the messages the controller has
 * always produced, byte for byte, so a host that assigns nothing renders exactly what it rendered
 * before. Four members are functions for the reason the surfaces' formatters are: the message has a
 * count in it, and "1 entry" against "2 entries" is a plural pair a language owns, not a suffix.
 *
 * What is not here: surface keys, operation names and the codes hosts exchange (`"prefsConfirm"`,
 * `"cardLayout"`, `"saved"`, `"uncertain"`). Those select behaviour, and a translated one would stop
 * matching. Nor are diagnostics: this carries what a person reads.
 */
data class VaultControllerStrings(
    // Shared
    val vaultLockedOrBackgrounded: String = "The vault is locked or backgrounded. Close and try again.",
    val vaultLocked: String = "The vault locked. Close and try again.",
    val progressSaving: String = "Saving…",
    val progressEnabling: String = "Enabling…",
    val progressRemoving: String = "Removing…",
    val progressExporting: String = "Exporting…",
    val actionSave: String = "Save",
    val actionEnable: String = "Enable",
    val actionDelete: String = "Delete",
    val actionExport: String = "Export",
    /** The wrong-password answer for unlock/restore surfaces; wired on every host (see the guard). */
    val authenticationFailed: String = "That password does not open this vault.",

    // Auto-lock
    val autoLockDelayInvalid: String = "Enter a delay of zero or more seconds.",
    val autoLockDelayUnsupported: String = "Choose a valid auto-lock delay.",
    val autoLockPolicyInvalid: String = "Choose a valid background lock policy.",
    val autoLockSaved: String = "Auto-lock settings updated.",
    val autoLockSaveFailed: String = "The auto-lock settings could not be saved. The previous lock policy is still active.",

    // Quick unlock
    val quickUnlockEnableFailed: String = "Quick unlock could not be enabled.",
    val quickUnlockEnabled: String = "Quick unlock enabled.",




    // Delete and artwork
    val deleteFailed: String = "The entry could not be removed.",
    val entryRemoved: String = "Entry removed.",
    val deleteStale: String = "The entry changed. Close and reopen delete confirmation.",
    val artworkStale: String = "The entry changed. Close and reopen the artwork picker.",
    val artworkUnknownName: String = "Unknown brand logo name.",
    val artworkSaveFailed: String = "The artwork could not be saved.",
    val artworkUpdated: String = "Artwork updated.",
    val visibilitySaveFailed: String = "The visibility change could not be saved.",

    // Backup export
    val backupPasswordMissing: String = "Enter a backup password first.",
    val backupPasswordMismatch: String = "The backup passwords do not match.",
    val backupWriteFailed: String = "The backup could not be written.",

    // Card display and preferences
    val cardDisplayInvalid: String = "Choose valid card display settings.",
    val cardDisplaySaveFailed: String = "The card display settings could not be saved. No changes were applied.",
    val appearanceInvalid: String = "Choose one of the appearance options.",
    val backupRetentionInvalid: String = "Choose how many automatic backups to keep (5, 10, 20 or 50).",
    val appearanceSaveFailed: String = "The appearance could not be saved.",
    val preferencesUnreadable: String = "That file is not an OfflineOTP preferences file this version can read.",
    val preferencesExportFailed: String = "The preferences could not be exported.",
    val preferencesImportFailed: String = "The preferences could not be saved. No settings were imported. Check available storage and try again.",
    val searchSettingsSaveFailed: String = "The search settings could not be saved.",
    val cardLayoutUpdated: String = "Card layout updated.",
    val settingsImported: (Long) -> String = { count -> "$count settings imported." },

    // Automatic backup
    val automaticBackupReopen: String = "Reopen automatic backup settings.",
    val automaticBackupBusy: String = "Automatic backups are already enabled or busy.",
    val automaticBackupBounds: String = "Choose an interval from 1–1440 minutes and retention from 1–100 files.",
    val automaticBackupPasswords: String = "Enter matching backup passwords within the supported length.",
    val automaticBackupRemovalFailed: String = "Could not remove saved configuration. It may resume on a later unlock.",
    val automaticBackupEnableFailed: String = "Could not enable or remember backups. Check destination permissions, matching passwords, interval and retention.",

    // File import
    val fileImportReselect: String = "Select and read this file again before importing.",
    val fileImportReadFailed: String = "The file could not be read. Select it and read it again.",
    val fileImportReread: String = "Read this file again before importing.",
    val importNoNewEntries: String = "The backup had no entries the vault does not already hold.",
    val mergedEntries: (Long) -> String = { count ->
        "Merged $count new " + (if (count == 1L) "entry" else "entries") + " into the vault"
    },
    val fairEmailReadFailed: String = "The FairEmail backup could not be read.",
    val thunderbirdInvalid: String = "That file is not a valid Thunderbird CSV export.",
    val passwordFileImportFailed: String = "That password file could not be imported.",

    // File arrival and new-vault restore
    val importFormatUnsupported: String = "Choose a supported import format.",
    val newVaultPasswordsDiffer: String = "The new vault passwords do not match.",
    /** Between a minimum and a maximum, because a language puts the two numbers in different places. */
    val newVaultPasswordRange: (Long, Long) -> String = { min, max ->
        "Use a new vault password between $min and $max characters."
    },
    val passwordTooShort: (Long) -> String = { min -> "Use at least $min characters." },
    val passwordTooLong: (Long) -> String = { max -> "Use at most $max characters." },
    val newVaultRecovery: String = "Restore did not report success, but a vault may have been written. " +
        "Preserve the vault and backup files. Return to unlock and try the new vault password; " +
        "do not create a replacement vault.",
    val vaultAlreadyExists: String = "A vault already exists here.",
    val newVaultReselect: String = "Select and open the backup again before restoring.",
    val newVaultReopen: String = "Open the backup again before restoring.",
    val newVaultRestoreFailed: String = "The backup could not be restored.",
    val vaultRestored: String = "Vault restored.",

    // PIN and counter
    val pinStale: String = "The entry changed. Close and reopen the PIN prompt.",
    val counterStale: String = "The entry changed. Close and reopen the counter editor.",
    val pinSaveFailed: String = "The PIN could not be saved.",
    val pinUpdated: String = "PIN updated.",
    val counterNotANumber: String = "HOTP counter must be a number",
    val counterSaveFailed: String = "The counter could not be saved.",
    val counterUpdated: String = "Counter updated.",

    // SSHBoss import
    val sshBossImportStale: String = "The vault or file changed. Close and reopen the import.",
    val sshBossOversized: String = "The selected key or password is too large.",
    val sshBossNothingFound: String = "No keys or sessions were found in this SSHBoss file.",
    val sshBossReadFailed: String = "Could not read the file. Check the format and password.",
    val sshBossImportSelectionMissing: String = "Read the file and select at least one valid key or session to import.",
    val sshBossImportFailed: String = "The SSHBoss selection could not be imported.",

    // SSHBoss export and shared export rules
    val sshBossExportStaleSelection: String = "The selection changed. Close and reopen the export.",
    val sshBossExportStale: String = "The vault or selection changed. Close and reopen the export.",
    val sshBossExportSelectionMissing: String = "Select at least one valid key or session to export.",
    val exportPasswordMismatch: String = "The export passwords do not match.",
    val exportPasswordInvalid: String = "Enter an export password within the supported length.",
    val sshBossExportFailed: String = "The SSHBoss vault could not be written.",

    // Email export
    val emailExportNoAccounts: String = "Select at least one valid email account to export.",
    val emailExportNoCredentials: String = "Select at least one valid credential to export.",
    val fairEmailWriteFailed: String = "The FairEmail backup could not be written.",
    val thunderbirdWriteFailed: String = "The Thunderbird CSV could not be written.",

    // Restore
    val backupFormatUnsupported: String = "Choose a supported backup format and encoding.",
    val restoreReselect: String = "Select and open this backup again before restoring.",
    val backupPasswordInvalid: String = "The backup password is empty or too long.",
    val backupReadFailed: String = "The backup could not be read.",
    val restoreRepreview: String = "Open and preview this backup again before restoring.",
    val restoreModeMissing: String = "Choose merge or replace before restoring.",
    val restoreFailed: String = "The backup could not be restored. Open and preview it again before retrying.",
    val restoredEntries: (Long) -> String = { count ->
        "Restored $count " + (if (count == 1L) "entry" else "entries")
    },

    // Vault password change
    val vaultPasswordUpdated: String = "Vault password updated.",
    /** Appended straight after [vaultPasswordUpdated], so it keeps the leading space that joins them. */
    val rekeyFollowUp: String = " Reconfigure remembered backups and re-enroll hardware unlock if enabled.",
    /** Appended after [vaultPasswordUpdated] on the Apple rekey path when biometric re-enrollment failed,
     * so it too keeps the leading space that joins them. */
    val rekeyFollowUpQuickUnlock: String = " Turn quick unlock back on if desired.",
    val rekeyFailed: String = "The vault password could not be updated.",
    val rekeyCurrentPassword: String = "Enter the current vault password.",
    val rekeyPasswordsDiffer: String = "The two passwords do not match.",
    val rekeyPasswordReused: String = "Choose a different new password.",
    /** Shown when a credential contains half of a UTF-16 character (an unpaired surrogate). */
    val passwordBrokenCharacter: String = "That password contains a broken character. Please re-type it.",
    val rekeyRecovery: String = "Password change did not report success. Try your current password, " +
        "then the new password if necessary. Preserve the vault and backup files if neither works; " +
        "do not create a replacement vault.",

    // Entry editor
    val confirmationSessionChanged: String = "The vault session changed. Close and reopen this dialog.",
    val entryEditorStale: String = "The entry or session changed. Close and reopen the editor.",
    val entryTypeInvalid: String = "Choose a supported entry type.",
    val entryTypeOtpOnly: String = "Only OTP types can be changed.",
    val entrySecretRequired: String = "Re-enter the secret when changing OTP type.",
    val entryFieldsInvalid: String = "Invalid entry. Check the fields and re-enter cleared credentials.",
    val entrySaveFailed: String = "The entry could not be saved.",
    val entrySaved: String = "Entry saved.",
    val copyNotSaved: String = "Nothing was copied: the vault could not be saved.",
    /** Shown after a successful copy; the phone renders the same sentence as its `toast_copied_to_clipboard`. */
    val copiedToClipboard: String = "Copied to clipboard",

    // Email editor
    val emailEditorStale: String = "The email entry or session changed. Close and reopen the editor.",
    val emailPortInvalid: String = "Server ports must be between 1 and 65535.",
    val emailAuthInvalid: String = "Authentication types must be numeric FairEmail IDs.",
    val emailFieldsInvalid: String = "Check the email address, host names, and credential fields.",
    val emailAccountSaveFailed: String = "The email account could not be saved.",
    val emailAccountSaved: String = "Email account saved.",
    val emailSettingsFieldsFailed: String = "Could not save email settings. Check server, port and sender fields; original retained.",
    val emailSettingsSaveFailed: String = "Could not save email settings. Original retained.",
    val emailSettingsSaved: String = "Email settings updated.",
    val emailEntryInvalid: String = "Invalid email entry. Check field values and JSON structure.",
    val emailEntrySaveFailed: String = "Could not save email entry. Original retained.",
    val emailEntrySaved: String = "Email entry updated.",
    val emailCredentialsInvalid: String = "Invalid email credentials. Re-enter changes to retry.",
    val emailCredentialsSaveFailed: String = "Could not save email credentials. Original entry retained; re-enter changes to retry.",
    val emailCredentialsRetained: String = "Could not save email credentials. Original retained.",
    val emailCredentialsSaved: String = "Email credentials updated.",

    // Password entries
    val passwordEmpty: String = "Enter a password to add.",
    val passwordFieldsMissing: String = "Enter a title, URL, or username.",
    val passwordAddFailed: String = "The password entry could not be added.",
    val passwordUpdateEmpty: String = "The password entry could not be updated. A password cannot be empty.",
    val passwordSaveFailed: String = "The password entry could not be saved to the vault.",
    val passwordEntryAdded: String = "Password added.",
    val passwordEntryUpdated: String = "Password entry updated.",

    // Link and QR payload import
    val vaultContextLost: String = "The vault is locked or backgrounded.",
    val qrImageMissing: String = "Choose a QR image first.",
    val payloadConfirmationPolicy: String = "Only import an export you trust. Exact duplicates are skipped. Additional accounts with an issuer already used in the vault or this export follow the option selected before collecting this batch.",
    val payloadImportedFormat: String = "Imported {count} accounts. Exact duplicates and excluded issuers are skipped.",
    val payloadProgressFormat: String = "Received {received} of {expected} parts. Paste or scan the next part; nothing is saved until the batch is complete.",
    val payloadDuplicateEntry: String = "This account is already in the vault.",
    val payloadDuplicatePart: String = "This part was already received. Paste or scan a different part.",
    val payloadDifferentExport: String = "This part belongs to another export. Finish this batch or cancel before starting another.",
    val payloadExpectedMigration: String = "A migration batch is pending. Paste or scan the next migration part, or cancel.",
    val payloadSaveFailed: String = "Could not save the import. No accounts were added; provide the URI or all migration parts again.",
    val linkMissing: String = "Enter a supported link first.",
    val linkImportAdded: String = "Scanned code imported. Review the new entry before copying a code.",
    val migrationImported: String = "Migration accounts imported.",
    val migrationDuplicateIssuer: String = "An account for this issuer already exists. Enable the checkbox to add another.",
    // The duplicate-issuer dialog the phone asks with its own resources; the shared faces ask the
    // same question through these words (docs/ui-convergence-plan.md, DV-12).
    val duplicateIssuerTitle: String = "Issuer already exists",
    val duplicateIssuerMessageFormat: String = "An account for %1\$s is already in your vault. Add another account from this issuer anyway?",
    val duplicateIssuerAddAnyway: String = "Add anyway",
    val migrationProgress: String = "Migration code scanned. Scan the remaining codes.",
    val linkImportFailed: String = "That code could not be imported."
) {
    /** The duplicate-issuer question with the issuer named in it, as the phone asks it. */
    fun duplicateIssuerMessage(issuer: String): String =
        duplicateIssuerMessageFormat.replace("%1\$s", issuer)
}
