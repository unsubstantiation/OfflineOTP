package com.fairuniversal.offlineotp.ui.portable

/** The words the hardware surfaces show. A host assigns its own copy; the defaults are the English. */
class VaultHardwareStrings {
    val unnamedAccount: String = "Unnamed account"
    val reopenSeedSelection: String = "Reopen account selection."
    val seedAccountChanged: String = "The account changed. Reopen selection."
    val seedAuthorizationRequired: String = "Explicit seed-export authorization is required."
    val reopenEnrollment: String = "Reopen enrollment for this vault session."
    val vaultKeyUnavailable: String = "The vault key is unavailable. Unlock with its password and try again."
    val reopenOperation: String = "Reopen this operation."
    var available: String = "available"
    var unavailable: String = "unavailable"
    var transportAvailability: (Boolean, Boolean) -> String = { nfc, usb ->
        "NFC: ${if (nfc) available else unavailable}. USB-C smart-card: ${if (usb) available else unavailable}. " +
            "Connected-key protocol support is checked separately."
    }
    val enrollTitle: String = "Enroll hardware vault unlock"
    val enrollInfo: String = "Creates a FIDO2 PRF credential and replaces this vault's local unlock record."
    val enrollDetail: String =
        "Keep the vault password and a verified backup. Old copied records are not revoked. " +
            "Failed/cancelled enrollment may leave a credential on the key. Requires user verification; " +
            "FIDO PIN is not the OATH password."
    val fidoPin: String = "FIDO PIN (optional for built-in UV)"
    val enrollNfc: String = "Enroll using NFC"
    val enrollUsb: String = "Enroll using USB-C"
    val enrollBusy: String = "Waiting for key and user verification…"
    val removeTitle: String = "Remove local hardware unlock?"
    val removeInfo: String =
        "Only removes the unlock record on this device. Does not reset the key, delete OATH/FIDO " +
            "credentials, revoke copied records, or change the vault password."
    val removeAction: String = "Remove local record"
    val done: String = "Done"
    val close: String = "Close / cancel"
    val closeOnly: String = "Close"
    val cancel: String = "Cancel"

    // ---- copying one vault account's seed to the key
    val seedTitle: String = "Copy account to security key"
    val seedInfo: String = "Export an OTP seed to a security key"
    val seedDetail: String =
        "The seed leaves this vault and is stored on the connected key. No existing ID is overwritten. " +
            "This does not remove the vault entry. HOTP copies start at the vault counter but will " +
            "advance independently; avoid using both copies."
    val seedSelected: String = "Selected account"
    val seedPassword: String = "OATH password (not FIDO PIN)"
    val seedTouch: String = "Require touch for codes"
    val seedConsent: String = "I authorize exporting this account's seed to the connected key"
    val seedNfc: String = "Copy seed using NFC"
    val seedUsb: String = "Copy seed using USB-C"
    val seedEmpty: String = "No compatible TOTP/HOTP accounts in this vault."
    val seedBusy: String = "Copying to key… Cancellation cannot undo a completed write."
    // The cancel-and-failure sibling of the rename/delete `…Uncertain` sentences: a copy whose
    // response was lost may already have written the credential to the key.
    val seedUncertain: String =
        "The copy did not report success. It may already have completed; check the key before retrying; no automatic retry was made. Vault unchanged."
    // The HOTP sibling of the rename/delete `…Uncertain` sentences: a calculate whose response was
    // lost may have advanced the key's counter.
    val hotpUncertain: String = "The key counter may have advanced before the connection ended. Check the account before retrying."

    // ---- the accounts the key is holding
    val oathTitle: String = "Security-key OATH accounts"
    val oathInfo: String = "OATH accounts on your security key"
    val oathDetail: String =
        "Read accounts, then explicitly calculate one code. HOTP advances the key counter and requires " +
            "consent. Deleting an account requires typed confirmation and OATH password re-entry. No seed " +
            "export or key reset; vault unchanged."
    val oathPassword: String = "OATH password (if set, enter for each operation)"
    val oathCounterConsent: String = "Allow one HOTP calculation to advance the key counter"
    val oathNfc: String = "Read with NFC"
    val oathUsb: String = "Read with USB-C"
    fun calculate(label: String): String = "Calculate: $label"
    val calculateHotpDetail: String = "HOTP — advances the key counter"
    val calculateTimeDetail: String = "Time-based code; may require touch"
    fun deleteSelect(label: String): String = "Delete from key: $label"
    fun renameSelect(label: String): String = "Rename on key: $label"
    val renameDetail: String = "Requires OATH rename support (YubiKey 5.3 or later)"
    val renameUnsupportedDetail: String = "Noncanonical hardware ID cannot safely use this SDK rename API"
    fun renameWarning(label: String): String =
        "Rename $label on the key only. Enter full new names; blank issuer removes it. Vault, seed, " +
            "period and counter unchanged. Existing IDs are refused, never overwritten. A started " +
            "command may finish after cancellation."
    val renameIssuer: String = "New issuer (optional)"
    val renameName: String = "New account name"
    val renameConfirmation: String = "Type RENAME to confirm this account"
    val renameConfirm: String = "Rename selected account on key"
    fun deleteWarning(label: String): String =
        "Permanently delete $label from this key? This cannot be undone. Vault unchanged."
    val deleteConfirmation: String = "Type DELETE to confirm this account"
    val deleteConfirm: String = "Permanently delete selected account"
    val code: String = "Code"
    val copyCode: String = "Copy code"
    val oathBusy: String = "Waiting for security key… Close to cancel."

    // ---- rename/delete completion and the empty-key case, shared with the Android `hardware_*`
    // faces (`strings_hardware.xml`); a guard pins the catalogue, the Android resources and the
    // Apple/desktop hosts to these one wording.
    val renameDone: String =
        "Account renamed on key. Vault unchanged. Read accounts again before another operation."
    val deleteDone: String =
        "Account deleted from key. Vault unchanged. Read accounts again before another operation."
    val renameUncertain: String =
        "Rename did not report success. It may already have completed or the key may not support " +
            "renaming. Read the key before retrying; no automatic retry was made. Vault unchanged."
    val deleteUncertain: String =
        "Deletion did not report success. It may already have completed; read the key before " +
            "retrying. No automatic retry was made. Vault unchanged."
    val oathEmpty: String = "No OATH accounts found on this key."
    val oathOperationFailed: String =
        "The key operation failed or timed out. Check the key protocol and PIN or OATH password, then try again."

    // ---- the idle line after a successful hardware read, and the two refusals before a write;
    // shared with the Android `hardware_no_candidates` face (`strings_hardware.xml`).
    /** Shown by the iPhone after a hardware list comes back with accounts: time-based codes are never persisted on the key. */
    val oathReady: String = "Ready. Codes are cleared on expiry or close."
    // ---- key-unlock enrollment, removal and unlock: the FIDO family, shared with the Android
    // `hardware_enroll_*`/`hardware_remove_*` faces (`strings_hardware.xml`). The enroll-uncertain
    // sentence is cancel-class like the copy/HOTP ones above: a command that did not report success
    // may already have left a credential on the key; cancellation cannot undo that.
    /** Shown after the key record is installed; Android resolves the same sentence as `hardware_enroll_done`. */
    val enrollDone: String = "Key unlock was set up. Keep your app password and a verified backup."
    /** Shown when enrollment did not report success; Android resolves the same sentence as `hardware_enroll_uncertain`. */
    val enrollUncertain: String =
        "Enrollment did not report success. Check PRF/UV support and PIN. No PIN retry was made. A credential may already have been created on the key; cancellation cannot undo that."
    /** Shown when the key enrolled but the local record could not be saved. */
    val enrollRecordUnsaved: String =
        "Key enrollment completed, but the local record could not be saved. Do not assume hardware unlock is enabled."
    /** Shown when enrollment reports no outcome at all and no specific error was carried. */
    val enrollFailed: String = "Enrollment failed."
    /** Title of the platform-quick-unlock enrollment (Windows Hello, a fingerprint reader, …). */
    val platformEnrollTitle: (String) -> String = { title -> "Enroll $title quick unlock" }
    /** The platform enrollment's opening line: presence is confirmed, then the local record is replaced. */
    val platformEnrollInfo: (String) -> String = { title ->
        "Confirms with $title, then replaces this data directory's local unlock record. " +
            "Keep your vault password and a verified backup." }
    /** The platform enrollment's busy line, while the method's own prompt is up. */
    val platformEnrollBusy: (String) -> String = { title -> "Waiting for $title…" }
    /** Shown after the platform quick-unlock record is installed. */
    val platformEnrollDone: (String) -> String = { title ->
        "$title quick unlock was set up. Keep your app password and a verified backup." }
    /** Shown when platform enrollment did not report success; there is no credential on any device to undo. */
    val platformEnrollUncertain: (String) -> String = { title ->
        "Enrollment with $title did not report success. Check the device and try again; no retry was made " +
            "automatically, and the previous local record may already have been replaced." }
    /** Title of the platform quick-unlock removal confirmation. */
    val platformRemoveTitle: (String) -> String = { title -> "Remove $title quick unlock" }
    /** Shown before the platform local record is removed. */
    val platformRemoveConfirm: (String) -> String = { title ->
        "Remove the $title quick-unlock shortcut? The app password and the vault are unchanged. " +
            "This does not turn off $title itself, change the vault password, or revoke copies of this record elsewhere." }
    /** Shown after the local record is gone; Android resolves the same sentence as `hardware_remove_done`. */
    val removeDone: String =
        "Key unlock shortcut removed. Use the vault password next time; hardware unlock requires enrollment again."
    /** Shown before the local record is removed; Android resolves the same sentence as `hardware_remove_confirm`. */
    val removeConfirm: String =
        "Remove the key unlock shortcut? The app password, the vault and the accounts on the hardware key are unchanged. This does not reset the key, change the vault password, or revoke copies of this record elsewhere."
    /** Shown when the record removal was attempted and not confirmed. */
    val removeRecordFailed: String =
        "Could not remove the local record. Do not assume hardware unlock was disabled."
    /** Shown when the stored local record fails to open. */
    val unlockRecordInvalid: String = "The local hardware-unlock record is invalid. Use the vault password."
    /** Shown when a hardware unlock attempt did not open the vault. */
    val unlockUncertain: String =
        "Hardware unlock failed, timed out or was cancelled. Check the enrolled PRF key, PIN and touch. No automatic retry was made. Password unlock remains available."
    /** Shown when a hardware operation finds no usable key at all. */
    val noKeyFound: String = "No PC/SC security key found."
    /** The refusal shown when a counter-based operation needs the user's explicit consent first. */
    val oathConsentRequired: String = "Allow counter advancement before calculating HOTP."
    /** The refusal for an out-of-policy FIDO PIN or vault key. */
    val invalidPin: String = "Invalid PIN or vault key."
    // ---- the reader's refusals before any key command is sent, and the hardware code-copied line.
    // The other builds refuse inside the shared surfaces, so these have no Android/desktop twin;
    // they live here so no host spells them itself.
    /** Shown when the OATH password exceeds the text bound. */
    val oathPasswordTooLong: String = "OATH password is too long."
    /** Shown when a delete-confirmed run has no account selected. */
    val deleteRequiresAccount: String = "Select an account before deletion."
    val readAgain: String = "Read the key again."
    val renameConfirmationRequired: String = "Select an account and type RENAME."
    val deleteConfirmationRequired: String = "Select an account and type DELETE."
    /** Shown when more than one operation is requested at once. */
    val selectOneOperation: String = "Select one account and one operation."
    /** Shown when the rename target is outside the portable OATH policy. */
    val renameRefused: String =
        "Unsupported account name or noncanonical old hardware ID. Read the key again. No command was sent."
    /** Shown after a hardware code is copied to the clipboard, which the platform clears itself. */
    val codeCopied: String = "Code copied. Clipboard clears automatically."
    /** Shown after the seed reaches the key; Android resolves the same sentence as `hardware_copy_done` (its HOTP counters stay independent). */
    val seedDone: String = "Account copied to key. Check that the codes work before removing the app copy."
    /** Shown when no vault account the OATH policy can copy exists; Android resolves the same sentence as `hardware_no_candidates`. */
    val seedNoCandidates: String = "No compatible TOTP or HOTP accounts are available to copy."
    /** Shown by the iPhone when one account's parameters fail the OATH copy policy; a refusal, not a failure. */
    val operationCanceled: String = "Hardware operation canceled."
    val operationStartFailed: String = "Could not start hardware operation."
    val resultInactive: String = "Hardware result discarded because the session is inactive. Read the key again before another operation."
    val codeExpired: String = "That security-key code expired. Calculate a fresh code."
    val clipboardUnavailable: String = "The system clipboard is unavailable."
    val seedUnsupported: String = "Unsupported OATH account parameters or name."
}
