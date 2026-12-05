package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the settings-export disclosure.
 *
 * The dialog used to take five defaulted `String` parameters — `title`, `message`, `backupPasswordLabel`,
 * `confirmLabel`, `dismissLabel` — with the English baked into the signature. That is the shape a census table
 * cannot see (a default argument is not a call site) and the shape that let the Android host translate three of
 * the five while the long [message] paragraph stayed English on every platform.
 *
 * [backupPasswordLabel] exists only where the platform can store a saved backup password (Android); the dialog
 * shows the checkbox only when the caller sets `allowBackupPassword`, so the wording travels with the decision but
 * does not create one.
 */
data class PreferencesExportStrings(
    val title: String = "Export preferences",
    val message: String = "Exports portable settings for this platform only. Vault entries, entry passwords and " +
        "vault authentication material are never included. The file is not encrypted; store it safely.",
    val backupPasswordLabel: String = "Include the backup password",
    val confirmLabel: String = "Choose destination",
    val dismissLabel: String = "Cancel"
)
