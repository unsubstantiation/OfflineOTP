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
    val cancel: String = "Cancel"
}
