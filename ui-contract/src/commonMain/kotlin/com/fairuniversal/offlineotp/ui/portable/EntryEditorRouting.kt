package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.ui.vault.EntryCreationMode

/** Semantic editor intent. Native model flags must not independently choose application forms. */
enum class EntryEditKind { MANUAL, PASSWORD, EMAIL_ACCOUNT, EMAIL_CONNECTIONS, EMAIL_CREDENTIALS }

object EntryEditorRouting {
    /** Mode-switch action rows use the same defaults as the global add action. */
    fun creationAction(action: String): EntryCreationDefaults? = when (action) {
        "switchToManualEditor" -> creation("OTP")
        "switchToPasswordEditor" -> creation("PASSWORDS")
        "switchToEmailEditor" -> creation("EMAILS")
        else -> null
    }

    /** Email subtype wins before generic password capability, matching imported account semantics.
     * Connections wins if a caller supplies both email sub-operation flags.
     */
    fun edit(isEmail: Boolean, isPassword: Boolean, emailSettings: Boolean = false,
             emailPasswords: Boolean = false): EntryEditKind = when {
        isEmail && emailSettings -> EntryEditKind.EMAIL_CONNECTIONS
        isEmail && emailPasswords -> EntryEditKind.EMAIL_CREDENTIALS
        isEmail -> EntryEditKind.EMAIL_ACCOUNT
        isPassword -> EntryEditKind.PASSWORD
        else -> EntryEditKind.MANUAL
    }

    /**
     * The global Add action is QR-first for OTP accounts. The decoded payload, rather than a
     * preliminary OTP-type choice, selects TOTP/HOTP/STEAM/mOTP or a multi-account migration.
     * Notes, SSH keys, passwords and email accounts keep their category-specific editors.
     *
     * This is deliberately separate from [creation]: that function still describes the explicit
     * manual-editor and mode-switch forms, including when a user chooses manual OTP entry.
     */
    fun qrImportForAdd(category: String): Boolean = when (category) {
        "PASSWORDS", "EMAILS", "NOTES", "SSH_KEYS" -> false
        else -> true
    }

    /** Category names are stable model identifiers, never translated labels. */
    fun creation(category: String): EntryCreationDefaults = when (category) {
        "PASSWORDS" -> EntryCreationDefaults(EntryCreationMode.PASSWORD, "TOTP")
        "EMAILS" -> EntryCreationDefaults(EntryCreationMode.EMAIL, "TOTP")
        "NOTES" -> EntryCreationDefaults(EntryCreationMode.MANUAL, "NOTE")
        "SSH_KEYS" -> EntryCreationDefaults(EntryCreationMode.MANUAL, "SSH_KEY")
        else -> EntryCreationDefaults(EntryCreationMode.MANUAL, "TOTP")
    }
}

/** Credential-free immutable projection; no draft, identity, session or callbacks. */
data class EntryCreationDefaults(val mode: EntryCreationMode, val kind: String)
