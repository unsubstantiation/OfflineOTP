package com.fairuniversal.offlineotp.ui.portable

/**
 * Wording for the operation forms: email export/accounts/settings, linking, artwork, Thunderbird
 * import, storage location, delete, the password forms, PIN and counter, backup export.
 *
 * These used to be written inside `:ui-contract`, which the prose census does not scan, so the only
 * thing a translation could have been handed was a finished English sentence. A host now assigns
 * [VaultOperationSurfaces.strings]; the defaults are the English the forms shipped with.
 *
 * Four members are functions for the same reason the other surfaces' are: the sentence has a name, a
 * count or a list inside it and a language decides where that goes. [thunderbirdQuestion] is one
 * function rather than a template plus a noun because "1 credential" and "2 credentials" are a plural
 * pair, not a suffix. [smtpIdentity] and [resetTo] are whole sentences around a value. [encryption]
 * selects among the three security words the same form prints as a toggle.
 *
 * Field keys, draft keys, row kinds and the codes sent to the store (`"1"`, `"993"`, `"toggle"`) are
 * not here: they are schema, not words, and a translated one would stop matching.
 */
data class VaultOperationStrings(
    // Shared buttons. `save` is also `form`'s default confirm label.
    val save: String = "Save",
    val cancel: String = "Cancel",
    val close: String = "Close",
    val done: String = "Done",
    /** The title of a surface the host asked for and the contract does not have. */
    val unsupportedAction: String = "Action",
    val emailEditTitle: String = "Edit email entry",
    val emailEditStale: String = "The email entry changed. Close and reopen the editor.",
    val export: String = "Export",
    val import: String = "Import",
    val add: String = "Add",
    val change: String = "Change",
    val enable: String = "Enable",
    val restore: String = "Restore",
    val delete: String = "Delete",
    val reset: String = "Reset",
    val selected: String = "Selected",

    // Email export.
    val exportFairEmail: String = "Export FairEmail backup",
    val exportThunderbirdCsv: String = "Export Thunderbird CSV",
    val emailExportWarning: String = "This FairEmail-compatible backup is not password protected and contains account passwords. Store it somewhere secure.",
    val thunderbirdExportWarning: String = "This Thunderbird-compatible CSV is not encrypted and contains passwords. Store it securely.",
    val chooseExportFile: String = "Choose file…",
    val exportFairEmailAction: String = "Export FairEmail backup",
    val exportThunderbirdAction: String = "Export Thunderbird credentials",
    val selectAccountsToExport: String = "Select the email accounts to export.",
    val selectCredentialsToExport: String = "Select the email credentials to export.",
    val emailAccountFallback: String = "Email account",
    val credentialFallback: String = "Credential",
    val choiceLabel: (String, String) -> String = { issuer, label ->
        com.fairuniversal.offlineotp.domain.AccountName.of(issuer, label, "")
    },
    val noEligibleCredentials: String = "There are no eligible credentials to export.",

    // Email account editor.
    val addEmailAccount: String = "Add email account",
    val editEmailAccount: String = "Edit email account",
    val blankKeepsStored: String = " (blank keeps stored)",
    val encryption: (String?) -> String = { raw ->
        when (raw?.toIntOrNull()) { 1 -> "STARTTLS"; 2 -> "None"; else -> "SSL" }
    },
    val accountSection: String = "Account",
    val displayName: String = "Display name",
    val emailAddress: String = "Email address",
    val artwork: String = "Artwork",
    val catalog: String = "Catalog",
    val incomingServerSection: String = "Incoming server",
    val protocol: String = "Protocol",
    val pop3: String = "POP3",
    val imap: String = "IMAP",
    val incomingProtocolCode: String = "Incoming protocol code",
    val serverHost: String = "Server host",
    val port: String = "Port",
    val security: String = "Security",
    val incomingSecurityCode: String = "Incoming security code",
    val authenticationType: String = "Authentication type",
    val userName: String = "User name",
    val password: String = "Password",
    val outgoingServerSection: String = "Outgoing SMTP server",
    val outgoingSecurityCode: String = "Outgoing security code",

    // Email settings editor.
    val editEmailSettings: String = "Edit email settings",
    val accountDisplayName: String = "Account display name",
    val incomingServer: String = "Incoming server",
    val incomingPort: String = "Incoming port",
    val incomingEncryption: String = "Incoming encryption",
    val incomingUsername: String = "Incoming username",
    val incomingAuth: String = "Incoming auth",
    val identities: String = "Identities",
    val removable: String = "Removable",
    val primary: String = "Primary",
    val added: String = "Added",
    val senderName: String = "Sender name",
    val senderEmail: String = "Sender email",
    val outgoingServer: String = "Outgoing server",
    val outgoingPort: String = "Outgoing port",
    val outgoingEncryption: String = "Outgoing encryption",
    val outgoingUsername: String = "Outgoing username",
    val outgoingAuth: String = "Outgoing auth",
    val addedSenderName: String = "Added sender name",
    val addedSenderEmail: String = "Added sender email",
    val addedOutgoingServer: String = "Added outgoing server",
    val addedOutgoingPort: String = "Added outgoing port",
    val addedOutgoingEncryption: String = "Added outgoing encryption",
    val addedOutgoingUsername: String = "Added outgoing username",
    val addedOutgoingAuth: String = "Added outgoing auth",

    // Email entry editor.
    val editEmailEntry: String = "Edit email entry",
    val issuer: String = "Issuer",
    val account: String = "Account",
    val entrySection: String = "Entry",
    val incomingAccountSection: String = "Incoming account",
    val smtpIdentity: (Int) -> String = { index -> "SMTP identity #$index" },

    // Email passwords.
    val changeEmailPasswords: String = "Change email passwords / tokens",

    // otpauth link import.
    val importLink: String = "Import otpauth:// link",
    val oneLinkOrPayload: String = "One link or QR payload",
    val link: String = "Link",
    val collecting: String = "Collecting",
    val imageReady: String = "Image ready",
    val imageFailed: String = "Image failed",
    val camera: String = "Camera",
    val cameraUnavailable: String = "The camera is not available here. Import a QR image or paste a link instead.",
    val passwordArchiveLabel: String = "Password archive",
    val migration: String = "Migration",
    val migrationReviewTitle: String = "Google Authenticator import",
    val migrationReviewAccounts: String = "Accounts to import",
    val migrationReviewConfirm: String = "Import accounts",
    val migrationReviewUnavailable: String = "This migration review is no longer available. Import the export again.",

    // Artwork chooser.
    val chooseArtwork: String = "Choose artwork",
    val resetTo: (String) -> String = { name -> "Reset to $name" },

    // Thunderbird import confirmation.
    val importThunderbirdCsv: String = "Import Thunderbird CSV",
    val thunderbirdQuestion: (Int) -> String = { count ->
        val noun = if (count == 1) "credential" else "credentials"
        "Import $count email $noun from this Thunderbird CSV? Identical entries will be skipped."
    },

    // Storage location.
    val storageLocation: String = "Storage location",
    val directory: String = "Directory",

    // Delete, empty and confirming.
    val deleteAccount: String = "Delete account?",
    /** The question itself, with the entry's name inside it; `VaultDeletePrompt` asks the same one. */
    val deleteQuestion: (String) -> String = { name -> "Are you sure you want to remove the account \"$name\"? This cannot be undone." },

    // Entry actions, copy pickers, details and the password editor. These were the last surfaces a host
    // built itself, and every word here was English inside the iOS host's builder.
    val entryActions: String = "Entry actions",
    val copyToken: String = "Copy token",
    val copyAccount: String = "Copy account",
    val copyPasswordRow: String = "Copy password",
    val revealOrHide: String = "Reveal or hide",
    val details: String = "Details",
    val passwordDetailsTitle: String = "Password details",
    val namedModalTitle: (String, String) -> String = { title, name -> "$title — $name" },

    val changeArtwork: String = "Change artwork…",
    val showQrCode: String = "Show QR code",
    val advanceCounter: String = "Advance counter",
    val setCounter: String = "Set counter…",
    val setPin: String = "Set PIN…",
    val copyNote: String = "Copy note",
    val copyPublicKey: String = "Copy public key",
    val copyPrivateKey: String = "Copy private key",
    val copySshPassword: String = "Copy SSH password",
    /** @param dialect the browser whose CSV dialect the export uses, e.g. `Chrome`; a name, not a word. */
    val exportPasswordCsv: (String) -> String = { dialect -> "Export as $dialect CSV…" },
    val exportArchive: String = "Export password file…",
    val copyIncomingPassword: String = "Copy incoming password",
    val copyOutgoingPassword: String = "Copy outgoing password",
    val deleteEntry: String = "Delete entry",
    val chooseFieldToCopy: String = "Choose field to copy",
    val choosePasswordToCopy: String = "Choose password to copy",
    val entryChanged: String = "The entry changed.",
    val tokenLabel: String = "Token",
    val noCopyableValue: String = "No copyable value is available for this entry.",
    val noCopyableAccount: String = "No copyable account is available for this entry.",
    val noCopyablePassword: String = "No copyable password is available for this entry.",
    val clipboardUnavailable: String = "The system clipboard is unavailable.",
    val copyConfirmedWithoutExpiry: String = "Copied to clipboard",
    val copyConfirmed: (String, Long) -> String = { label, seconds -> "$label copied — the clipboard clears in $seconds s" },
    val counterStepped: String = "Counter stepped. Copy the new code for this step.",
    val counterUnavailable: String = "This entry has no counter to step.",
    val entryMoved: String = "Entry moved.",
    val entryMoveFailed: String = "This entry cannot be moved here.",
    val noQrLink: String = "This entry has no QR link.",
    val unsupportedLink: String = "Unsupported link.",
    val exportGroupChanged: String = "The password export group changed. Reopen the export dialog.",
    val passwordChoiceUnavailable: String = "That password choice is no longer available.",
    val noPasswordToCopy: String = "This entry has no password to copy.",
    val noOutgoingPasswordToCopy: String = "This identity has no outgoing password to copy.",
    val noValueToCopy: (String) -> String = { label -> "This entry has no ${label.lowercase()} to copy." },
    val connectionPassword: String = "Connection password",
    val incomingPassword: String = "Incoming password",
    val outgoingPassword: String = "Outgoing password",
    /** @param position the identity's place in the list, counted from 1. */
    val outgoingPasswordAt: (Int) -> String = { position -> "Outgoing #$position password" },
    val periodShort: String = "Period",
    val destination: String = "Destination",
    val archiveSize: String = "Archive size",
    val bytes: (Int) -> String = { count -> "$count bytes" },
    val seconds: (Int) -> String = { value -> "$value s" },
    val copyUserName: String = "Copy user name",
    val columnsCount: (Int) -> String = { count -> "$count columns" },
    val showPasswords: String = "Show passwords",
    val hidePasswords: String = "Hide passwords",
    val editPassword: String = "Edit password",
    val editPasswordArchive: String = "Edit password archive",
    val passwordColumnsKept: String = "Notes, GUIDs, timestamps and other stored columns are kept as they are.",
    val newPasswordKeepsStored: String = "New password (blank keeps the stored one)",
    val archiveFlag: String = "Archive",
    val customFlag: String = "Custom",
    val passwordEditUnsupported: String = "This entry cannot be edited here.",
    val qrCode: String = "QR code",

    // OTP / note / SSH-key entry editor. Its rows are built in `VaultOperationSurfaces.manualEntry`, so the
    // titles live here with the other forms' rather than in the host that used to spell them.
    val addEntry: String = "Add entry",
    val editEntry: String = "Edit entry",
    val type: String = "Type",
    val secret: String = "Secret",
    val publicKey: String = "Public key",
    val privateKey: String = "Private key",
    val sshHost: String = "SSH host",
    val sshPort: String = "SSH port",
    val sshUsername: String = "SSH user name",
    val sshPassword: String = "SSH password",
    val digits: String = "Digits",
    val period: String = "Period (seconds)",
    val algorithm: String = "Algorithm",
    val qr: String = "QR",
    val showingQr: String = "Showing QR",
    val size: String = "Size",
    val bits: String = "Bits",

    // Password create.
    val addPassword: String = "Add password",
    val websiteLoginSection: String = "Website login",
    val titleIssuer: String = "Title / Issuer",
    val url: String = "URL",
    val username: String = "Username",
    val note: String = "Note",

    // Vault password change (rekey).
    val changeVaultPassword: String = "Change vault password",
    val rekeyDetail: String = "The new password is never used as a backup password",
    val currentPassword: String = "Current password",
    val newPassword: String = "New password",
    val confirmNewPassword: String = "Confirm new password",

    // Quick unlock.
    val enableQuickUnlock: String = "Enable quick unlock",
    val enableQuickUnlockDetail: String = "Enter the vault password to turn this on.",
    val vaultPassword: String = "Vault password",

    // Restore.
    val restoreEncryptedBackup: String = "Restore encrypted backup",
    val restoreDetail: String = "Use the export password, or the vault recovery password for a full vault file copy",
    val backupPassword: String = "Backup password",
    val entries: String = "Entries",

    // FairEmail import.
    val importFairEmailBackup: String = "Import FairEmail backup",
    val backupPasswordOptional: String = "Backup password (optional)",
    val accounts: String = "Accounts",

    // mOTP PIN and HOTP counter.
    val enterMotpPin: String = "Enter mOTP PIN",
    val entry: String = "Entry",
    val pin: String = "PIN",
    val setHotpCounter: String = "Set HOTP counter",
    val counter: String = "Counter",

    // Backup export.
    val backupExport: String = "Back up or export vault",
    val backupExportDetail: String = "Full file copy uses your vault recovery password. It copies the saved encrypted vault unchanged, not device preferences or local unlock records. Separate exports below can use another password.",
    val saveFullVaultCopy: String = "Save full vault file copy",
    val currentRecoveryPassword: String = "Current vault recovery password (migration only)",
    val migrateLegacyVault: String = "Migrate legacy vault and save full copy",
    val migrationInfo: String = "Migration keeps the password and entries, preserves original encrypted bytes in the local rollback file, then upgrades the saved file. Ordinary open/save never migrates.",
    val confirmBackupPassword: String = "Confirm backup password"
)
