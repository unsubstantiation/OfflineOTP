package com.fairuniversal.offlineotp.ui.portable

/** The words the hardware surfaces show. A host assigns its own copy; the defaults are the English. */
class VaultHardwareStrings {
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
    val renameWord: String = "RENAME"
    val deleteWord: String = "DELETE"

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
}
