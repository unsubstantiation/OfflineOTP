package com.fairuniversal.offlineotp.ui.portable

/** Wording identities for [BackupSourceFlow]; a host maps each to its own catalogue. */
enum class BackupSourceText(val fallback: String) {
    TITLE("Backup password source"),
    VAULT_PASSWORD("App password"), SEPARATE_PASSWORD("Separate password"), VAULT_COPY("Full saved vault file copies"),
    INTRO("Full vault copies use the vault recovery password and run after successful saves while unlocked, using the configured destination and retention. Migrate a legacy vault in Backups first. Separate password modes remain exports. No new locked-vault or periodic background job is enabled."),
    REMOVE_TITLE("Remove the old stored backup password?"),
    REMOVE_WARNING("An older version stored a separate backup password on this device. Switching modes removes that stored copy. Older backups still need their original password; make sure you know it before continuing."),
    SAVE("OK"), CANCEL("Cancel"), SAVE_FAILED("Could not save settings. Please try again."),
    REMOVE_FAILED("Could not remove the old stored backup password."),
    MIGRATION_REQUIRED("Full file copies require a self-contained vault. Open Backups and migrate the legacy vault first.")
}
