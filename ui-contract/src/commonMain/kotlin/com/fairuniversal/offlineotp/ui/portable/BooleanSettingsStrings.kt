package com.fairuniversal.offlineotp.ui.portable

/** The words of the yes/no settings dialogs, each with the catalogue key its translations live under. */
enum class BooleanSettingsText(val fallback: String, val key: String?) {
    PANIC_TITLE("Panic actions", "settings_title_panic"),
    PANIC_INTRO("Choose actions for future panic triggers. Saving does not run them now. A later panic trigger can permanently wipe accounts or reset settings. Leave every option unchecked to disable these actions.", "settings_desc_shared_panic"),
    PANIC_WIPE_ACCOUNTS("Wipe all accounts", "settings_entries_panic_0"),
    PANIC_RESET_SETTINGS("Reset app settings", "settings_entries_panic_1"),
    SCREEN_PRIVACY_TITLE("Screen privacy", "settings_title_screen_privacy"),
    INPUT_PROTECTION_TITLE("Accessibility and autofill", "settings_title_input_protection"),
    VAULT_BEHAVIOR_TITLE("Vault behavior", "settings_title_vault_behavior"),
    BACKUP_FILES_TITLE("Backup files and destination", "settings_title_backup_files"),
    SCREEN_PRIVACY_INTRO("Choose whether screenshots are allowed and whether the vault re-locks when the screen turns off.", "settings_desc_screen_privacy"),
    ALLOW_SCREENSHOTS("Enable screenshots", "settings_title_enable_screenshot"),
    RELOCK_ON_SCREEN_OFF("Re-lock on screen off", "settings_title_relock_screen_off"),
    BLOCK_ACCESSIBILITY("Block accessibility services", "settings_title_block_accessibility"),
    BLOCK_ACCESSIBILITY_DETAIL("Hide password fields from accessibility services. Do not enable if you use them.", "settings_desc_block_accessibility"),
    BLOCK_AUTOFILL("Block autofill", "settings_title_block_autofill"),
    BLOCK_AUTOFILL_DETAIL("Block autofill from accessing password fields", "settings_desc_block_autofill"),
    AUTO_UNLOCK_AFTER_AUTOFILL("Unlock automatically after autofill", "settings_title_auto_unlock_after_autofill"),
    AUTO_UNLOCK_AFTER_AUTOFILL_DETAIL("Unlock after autofill fills the password", "settings_desc_auto_unlock_after_autofill"),
    MINIMIZE_ON_COPY("Minimize on copy", "settings_title_minimize_on_copy"),
    MINIMIZE_ON_COPY_DETAIL("Minimize the app after copying a token", "settings_desc_minimize_on_copy"),
    FOCUS_SEARCH_ON_START("Focus search on app start", "settings_title_focus_search_on_start"),
    FOCUS_SEARCH_ON_START_DETAIL("Focus search when the app opens", "settings_desc_focus_search_on_start"),
    HIDE_GLOBAL_TIMEOUT("Hide global timeout bar", "settings_title_hide_global_timeout"),
    HIDE_GLOBAL_TIMEOUT_DETAIL("Hide the global timeout bar shown at the top of the screen", "settings_desc_hide_global_timeout"),
    APPEND_DATE_TIME("Append date and time", "settings_title_backup_append_date"),
    APPEND_DATE_TIME_DETAIL("Append the current date and time to the suggested backup filename", "settings_desc_backup_append_date"),
    ASK_FOR_DESTINATION("Ask for filename", "settings_title_backup_ask"),
    ASK_FOR_DESTINATION_DETAIL("Ask for a filename when creating a backup", "settings_desc_backup_ask"),
    SAVE("OK", "button_ok"),
    CANCEL("Cancel", "button_cancel"),
    SAVE_FAILED("Could not save settings. Please try again.", "settings_save_failed"),
    /** Beside a row the system decides; no translation exists yet. */
    SYSTEM_DECIDES("OfflineOTP cannot change this on this system.", null),
    NO_AUTOFILL("This system has no autofill for apps.", null),
    NO_PANIC_TRIGGER("Nothing on this system can send a panic trigger.", null)
}
