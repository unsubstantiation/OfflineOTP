package com.fairuniversal.offlineotp.ui.portable

/**
 * Wording for the two settings projections: the settings screen and the backups/tools menu.
 *
 * These used to be written inside `:ui-contract`, which the prose census does not scan, so the only thing
 * a translation could have been handed was a finished English sentence. A host now assigns
 * [VaultSettingsSurfaces.strings]; the defaults are the English the screens shipped with.
 *
 * Five of these members are functions for the same reason the vault catalogue's are: the sentence has a
 * number, a name or a list inside it, and a language decides where that goes. [timeout] is one function
 * rather than three templates because "1 minute" and "6 minutes" are a plural pair, not a suffix.
 */
data class VaultSettingsStrings(
    val title: String = "Settings",
    val description: String = "Change how this window, this vault and its backups behave.",
    val quickUnlockSection: String = "Quick unlock",
    val securitySection: String = "Security",
    val vaultSection: String = "Vault",
    val hardwareSection: String = "Hardware keys",
    val preferencesSection: String = "Preferences",
    val backupPolicySection: String = "Backup",
    val aboutSection: String = "About",

    val enableQuickUnlock: String = "Enable quick unlock",
    val disableQuickUnlock: String = "Disable quick unlock",
    val quickUnlockDetail: (String) -> String = { title -> "Unlock with $title on this device." },

    val autoLock: String = "Auto-lock after inactivity",
    val timeoutDisabled: String = "Disabled",
    val timeout: (Long) -> String = { seconds ->
        when {
            seconds <= 0L -> timeoutDisabled
            seconds == 60L -> "Currently 1 minute"
            seconds % 60 == 0L -> "Currently ${seconds / 60} minutes"
            else -> "Currently $seconds seconds"
        }
    },
    val changePassword: String = "Change vault password",

    val cardLayout: String = "Card layout",
    val layoutDetail: (String) -> String = { raw ->
        "Currently " + raw.lowercase().replaceFirstChar { it.uppercase() }
    },
    val searchFields: String = "Search fields",
    val searchAccount: String = "Account",
    val searchIssuer: String = "Issuer",
    val searchSummary: (List<String>) -> String = { names -> names.joinToString(", ") },
    val hideIssuer: String = "Hide issuer while concealed",
    val showIssuer: String = "Show issuer while concealed",
    val hiddenUntilRevealed: String = "Hidden until revealed",
    val shownWhileConcealed: String = "Shown while concealed",
    val entries: String = "Entries",
    val storageLocation: String = "Storage location…",
    val language: String = "Language",

    val hardwareOath: String = "Security-key OATH accounts…",
    val hardwareOathDetail: String = "NFC / USB-C OATH read and explicit calculation; compatible keys only",
    val hardwareSeedCopy: String = "Copy vault OTP account to security key…",
    val hardwareEnroll: String = "Enroll / replace hardware vault unlock…",
    val hardwareRemove: String = "Remove local hardware unlock…",

    val prefsExport: String = "Export preferences…",
    val prefsImport: String = "Import preferences…",
    val about: String = "About OfflineOTP",
    val appearance: String = "Appearance",
    val appearanceDetail: (String) -> String = { raw ->
        when (raw.trim().lowercase()) {
            "light" -> "Currently Light"
            "dark" -> "Currently Dark"
            "black" -> "Currently Black"
            else -> "Currently Follow system"
        }
    },

    val backupsTitle: String = "Backups",
    val backupsDescription: String = "Export, restore and transfer the accounts in this vault.",
    val importExportSection: String = "Import and export",
    val encryptedBackupSection: String = "Encrypted backup",
    val backupExport: String = "Export encrypted backup…",
    val backupExportDetail: String = "Argon2id + AES-256-GCM",
    val backupImport: String = "Import encrypted backup…",
    val automaticBackup: String = "Automatic encrypted backups…",
    val automaticBackupDetail: String = "Foreground unlocked-session scheduling, separate password and retention",
    val timestampLabel: (Boolean) -> String = { on -> "Timestamp backup filenames: " + if (on) "On" else "Off" },
    val timestampOnDetail: String = "Appends YYYY-MM-DD_HH-mm-ss to exported backup filenames",
    val timestampOffDetail: String = "Uses fixed otp_accounts.json.aes filename",

    val otherFormatsSection: String = "Other formats",
    val csvExport: String = "Export passwords as browser CSV…",
    val archiveExport: String = "Export password archive…",
    val importPasswordsCsv: String = "Import browser passwords…",
    val uriImport: String = "Import an otpauth:// link…",
    val qrCamera: String = "Scan an otpauth:// QR code…",
    val qrImage: String = "Import QR image…",

    val emailClientsSection: String = "Email clients",
    val fairEmailExport: String = "Export FairEmail backup…",
    val fairEmailImport: String = "Import FairEmail backup…",
    val thunderbirdExport: String = "Export Thunderbird CSV…",
    val thunderbirdImport: String = "Import Thunderbird CSV…",

    val linksSection: String = "OfflineOTP links",
    val sshBossExport: String = "Export to SSHBoss vault…",
    val sshBossImport: String = "Import from SSHBoss vault…",

    val done: String = "Done",
    val close: String = "Close",

    // The settings-page rows the phone's preference page has always drawn and the desktop now
    // draws beside it: the same words, so the same page reads the same on both builds. The keys
    // are the phone's resource names; a locale without a face falls back to these defaults.
    val authentication: String = "Authentication",
    val encryption: String = "Database encryption",
    val biometric: String = "Disable Biometric Unlock",
    val panic: String = "Panic actions",
    val screenPrivacy: String = "Screen privacy",
    val inputProtection: String = "Accessibility and autofill",
    val tapToRevealTimeout: String = "Tap-to-reveal timeout",
    val themeMode: String = "Theme mode",
    val themeBlackAuto: String = "Black theme",
    val theme: String = "Theme",
    val vaultBehavior: String = "Vault behavior",
    val tapSingle: String = "Single-tap",
    val tapDouble: String = "Double-tap",
    val backupBroadcasts: String = "Backup broadcasts",
    val backupPassword: String = "Separate backup password",
    val backupPasswordSource: String = "Encrypted backup password source",
    val autoBackupMode: String = "Automatic backup",
    val backupFiles: String = "Backup files and destination",
    val backupRetention: String = "Keep automatic backups",
    val backupLocation: String = "Default backup location",
    val specialFeatures: String = "Enable special features",
    val clearKeystore: String = "Clear KeyStore"
)

/** The tools menu is a shortcut list, distinct from the full settings and backup sections. */
object VaultToolHeadings {
    const val IMPORT = "Import accounts"
    const val BACKUP = "Encrypted backups"
    const val SETTINGS = "Display and security"

    fun imports(locale: String?) = ComposeLocales.of(locale, "google_import_button") ?: IMPORT
    fun backups(locale: String?) = ComposeLocales.of(locale, "compose_backup_tools") ?: BACKUP
    fun settings(locale: String?) = ComposeLocales.of(locale, "compose_settings_tools") ?: SETTINGS
}
