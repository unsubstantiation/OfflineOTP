package com.fairuniversal.offlineotp.ui.portable

/** Wording identities for [EncryptionSelectionFlow]; a host maps each to its own catalogue. */
enum class EncryptionSelectionText(val fallback: String) {
    TITLE("Encryption"), WARNING_TITLE("Warning"),
    WARNING("OfflineOTP will change the database encryption. Keep a backup before continuing."),
    PORTABLE("Portable vaults require password recovery. Use biometrics or a security key for local quick unlock; the vault cannot be changed to device-only encryption."),
    PASSWORD_AUTH_REQUIRED("Set Authentication to Password first."),
    PASSWORD_REQUIRED("Set a password before changing the encryption."),
    UNAVAILABLE("Could not read encryption settings. Please try again."),
    CONFIRM("OK"), CANCEL("Cancel")
}
