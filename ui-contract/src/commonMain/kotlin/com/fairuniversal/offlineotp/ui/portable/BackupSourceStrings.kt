package com.fairuniversal.offlineotp.ui.portable

/** Wording identities for [BackupSourceFlow]; a host maps each to its own catalogue. */
enum class BackupSourceText(val fallback: String) {
    TITLE("Backup password source"),
    VAULT_PASSWORD("App password"), SEPARATE_PASSWORD("Separate password"), VAULT_COPY("Full saved vault file copies"),
    INTRO("Full vault copies use the vault recovery password and run after successful saves while unlocked, using the configured destination and retention. Separate password modes remain exports. No new locked-vault or periodic background job is enabled."),
    SAVE("OK"), CANCEL("Cancel"), SAVE_FAILED("Could not save settings. Please try again.")
}
