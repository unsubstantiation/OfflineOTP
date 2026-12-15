package com.fairuniversal.offlineotp.ui.portable

/** Wording identities for [SecurityOperationPresentation]; a host maps each to its own catalogue. */
enum class SecurityOperationText(val fallback: String) {
    TITLE("Settings"), WORKING("Changing encryption…"),
    AUTH_FAILED("Authentication failed."), NO_KEY("No encryption key was returned."),
    SUCCESS("Encryption changed."), FAILED("Could not change encryption."),
    BACKUP_FAILED("Could not create an internal backup. Encryption was not changed.")
}
