package com.fairuniversal.offlineotp.ui.portable

/** Wording identities for [BackupPasswordFlow]; a host maps each to its own catalogue. */
enum class BackupPasswordText(val fallback: String) {
    TITLE("Backup password"), DESCRIPTION("Set a separate password for backup exports."),
    PASSWORD("Password"), CONFIRMATION("Confirm password"), SHOW("Show password"), HIDE("Hide password"),
    SAVE("OK"), CANCEL("Cancel"), SAVE_FAILED("Could not save settings. Please try again.")
}
