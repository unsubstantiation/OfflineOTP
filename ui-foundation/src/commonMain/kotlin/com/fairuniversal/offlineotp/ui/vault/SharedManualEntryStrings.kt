package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared OTP / note / SSH-key entry form.
 *
 * Same rule as the other shared wording values: `:ui-foundation` may not depend on `:jvm-adapters`, so the
 * messages sit beside the dialog with the English text as the default, and a host with translations
 * resolves them. Android renders its own entry screens, so the desktop (no resource bundle) and the
 * Kotlin/Native host render these defaults.
 *
 * Type names (`TOTP`, `HOTP`, `STEAM`, `MOTP`, `NOTE`, `SSH_KEY`) are protocol vocabulary and stay as
 * they are; [keysKind] is the one the form renames. The three "remove stored …" actions and their undo
 * labels are separate fields on purpose: they name different secrets (`Password`, `PIN`, `SSH password`),
 * and a translation may need a different grammatical object for each.
 */
data class SharedManualEntryStrings(
    val addTitle: String = "Add entry",
    val editTitle: String = "Edit entry",

    /** @param kind the type name, or [keysKind] for an SSH key. */
    val typeLine: (String) -> String = { kind -> "Type: $kind" },
    val keysKind: String = "Keys",
    val editingNote: String = "Stored note and OTP fields are shown for editing. Changing OTP type clears the secret and timing; re-enter them for the new type. Leave fields blank to keep stored values. Removal choices apply only when you Save.",

    // The create-mode switch links to the other entry forms.
    val switchToPassword: String = "Website password",
    val switchToEmail: String = "Email account",
    val switchToUriImport: String = "Import otpauth:// link",

    // Artwork row.
    val keepCurrent: String = "Keep current",
    val automaticFromIssuer: String = "Automatic from issuer",
    val keepCurrentArtwork: String = "Keep current artwork",
    /** @param summary either one of the labels above or a chosen artwork name. */
    val artworkLine: (String) -> String = { summary -> "Artwork: $summary" },
    val chooseArtwork: String = "Choose artwork",

    // Fields.
    val issuerField: String = "Issuer",
    val accountField: String = "Account",
    /**
     * The note form shows the same two stored fields (issuer and account) but names them by what a
     * note holds, so notes are not described as one-time-password accounts. No stored value, key,
     * search field or export column changes: only the two labels on the note form.
     */
    val nameField: String = "Name",
    val subtitleField: String = "Subtitle",
    val secretField: String = "Secret",
    val hiddenNoteField: String = "Hidden Note",
    val privateKeyField: String = "Private key",
    val newPrivateKeyField: String = "New private key (blank keeps stored)",
    val digitsField: String = "Digits",
    val counterField: String = "Counter",
    val periodField: String = "Period (seconds)",
    /** @param algorithm the hash name, which is protocol vocabulary. */
    val algorithmLine: (String) -> String = { algorithm -> "Algorithm: $algorithm" },
    val motpNote: String = "mOTP uses six digits, ten-second steps and MD5; these are protocol-defined.",
    val passwordField: String = "Password",
    val pinField: String = "PIN (optional)",
    val publicKeyField: String = "Public key",
    val sshHostField: String = "Host (optional)",
    val sshPortField: String = "Port (optional)",
    val sshUsernameField: String = "Username (optional)",
    val sshPasswordField: String = "Password (optional)",
    val newSshPasswordField: String = "New SSH password (blank keeps stored)",


    // Removing a stored secret is an explicit, undoable choice in the edit form.
    val removePassword: String = "Remove stored Password",
    val undoRemovePassword: String = "Will remove Password — undo",
    val removePin: String = "Remove stored PIN",
    val undoRemovePin: String = "Will remove PIN — undo",
    val removeSshPassword: String = "Remove stored SSH password",
    val undoRemoveSshPassword: String = "Will remove SSH password — undo",

    // Edit-mode actions.

    val showQrCode: String = "Show QR code",
    /** The QR overlay [showQrCode] opens, and the action that closes it. */
    val qrTitle: String = "QR code",
    val close: String = "Close",
    val shareKeystrokes: String = "Share as keystrokes",
    val viewDetails: String = "View details",
    val delete: String = "Delete",

    val saving: String = "Saving…",
    val save: String = "Save",
    val cancel: String = "Cancel"
)
