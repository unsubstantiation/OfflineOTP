package com.fairuniversal.offlineotp.ui.portable

/** The words of [BackupPasswordFlow], each with the catalogue key its translations live under. */
enum class BackupPasswordText(val fallback: String, val key: String?) {
    TITLE("Separate backup password", "settings_title_backup_password"),
    DESCRIPTION("Enter and confirm a separate backup password. Leave both fields blank to clear it. Existing backups still need their original password. This does not change the selected backup password source. New saved passwords are protected by the unlocked vault key; after vault-key recovery or a key change, re-enter this password if automatic export cannot resume.", "settings_desc_shared_backup_password"),
    PASSWORD("Enter new password", "settings_hint_password"),
    CONFIRMATION("Confirm password", "settings_hint_password_confirm"),
    SHOW("Show password", "compose_email_show_password"),
    HIDE("Hide password", "compose_email_hide_password"),
    SAVE("OK", "button_ok"),
    CANCEL("Cancel", "button_cancel"),
    SAVE_FAILED("Could not save settings. Please try again.", "settings_save_failed")
}
