package com.fairuniversal.offlineotp.ui.portable

/** The words of [BackupSourceFlow], each with the catalogue key its translations live under. */
enum class BackupSourceText(val fallback: String, val key: String?) {
    TITLE("Encrypted backup password source", "settings_title_backup_password_source"),
    VAULT_PASSWORD("Use app password", "settings_backup_password_source_app"),
    SEPARATE_PASSWORD("Use separate backup password (configure above)", "settings_backup_password_source_separate"),
    VAULT_COPY("Full saved vault file copies", null),
    INTRO("The first two seal an export with that password. Full copies are the saved vault file itself and open with the vault password.", null),
    SAVE("OK", "button_ok"),
    CANCEL("Cancel", "button_cancel"),
    SAVE_FAILED("Could not save settings. Please try again.", "settings_save_failed")
}
