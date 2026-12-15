package com.fairuniversal.offlineotp.ui.portable

/** Wording identities for [BiometricDisableFlow]; a host maps each to its own catalogue. */
enum class BiometricDisableText(val fallback: String) {
    TITLE("Disable Biometric Unlock"),
    WARNING("Require the vault password instead of biometric unlock on this device?"),
    CONFIRM("OK"), CANCEL("Cancel"),
    FAILED("Could not save settings. Please try again."), COMPLETE("Biometric unlock is off.")
}
