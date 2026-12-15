package com.fairuniversal.offlineotp.ui.portable

/** Wording identities for [HardwareConsentFlow]; a host maps each to its own catalogue. */
enum class HardwareConsentText(val fallback: String) {
    TITLE("Hardware keys"), ENROLL_TITLE("Register key unlock"), REMOVE_TITLE("Remove key unlock"),
    ADVANCE_WARNING("Calculating this HOTP code advances the counter on the hardware key. Continue?"),
    ENROLL_WARNING("Register a replacement key-unlock shortcut for this password vault. The vault password still works."),
    REMOVE_WARNING("Remove the key unlock shortcut? The vault password and accounts on the key are unchanged."),
    PASSWORD_REQUIRED("Key unlock requires password encryption and password authentication."),
    PIN("FIDO PIN (if required)"), CONFIRM("OK"), CANCEL("Cancel")
}
