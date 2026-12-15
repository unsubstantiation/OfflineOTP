package com.fairuniversal.offlineotp.ui.portable

/** Wording identities for [AuthenticationSelectionFlow]; a host maps each to its own catalogue. */
enum class AuthenticationSelectionText(val fallback: String) {
    TITLE("Authentication"), CONFIRM("OK"), CANCEL("Cancel"),
    PASSWORD_REQUIRED("Password encryption requires password authentication."),
    DEVICE_NOT_SECURE("Set up a secure device lock before enabling device authentication."),
    UNAVAILABLE("Could not read authentication settings. Please try again.")
}
