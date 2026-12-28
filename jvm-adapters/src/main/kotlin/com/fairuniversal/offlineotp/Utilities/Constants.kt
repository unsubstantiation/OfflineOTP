package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.BackupExportNaming

/** App-wide enums, activity request codes, intent extras, and cryptographic parameters. */
object Constants {
    // Enums

    /** The kind of backup file; UNAVAILABLE disables the backup/restore controls. */
    enum class BackupType {
        ENCRYPTED, UNAVAILABLE
    }

    /** The notification channels used for automatic backups. */
    enum class NotificationChannel {
        BACKUP_FAILED, BACKUP_SUCCESS
    }

    /** The entry fields the search looks at (any combination of them). */
    enum class SearchIncludes {
        LABEL, ISSUER
    }

    /** The selectable entry card layouts. */
    enum class CardLayouts {
        COMPACT, DEFAULT, FULL
    }

    /** When an automatic encrypted backup is written. */
    enum class AutoBackup {
        OFF, NEW_ENTRIES, ALL_EDITS
    }

    /** How an overlong label is displayed on the card. */
    enum class LabelDisplay {
        TRUNCATE, SCROLL, MULTILINE
    }

    // Intents (1xx = MainActivity, 2xx = BackupActivity, 3xx = SettingsActivity)
    const val INTENT_MAIN_AUTHENTICATE = 100
    const val INTENT_MAIN_SETTINGS = 101
    const val INTENT_MAIN_BACKUP = 102
    const val INTENT_MAIN_INTRO = 103
    const val INTENT_MAIN_QR_OPEN_IMAGE = 104
    const val INTENT_MAIN_PASSWORD_IMPORT = 105
    const val INTENT_MAIN_PASSWORD_EXPORT = 106
    const val INTENT_MAIN_EMAIL_IMPORT = 107
    const val INTENT_MAIN_EMAIL_EXPORT = 108
    const val INTENT_MAIN_THUNDERBIRD_IMPORT = 109
    const val INTENT_MAIN_THUNDERBIRD_EXPORT = 110
    const val INTENT_MAIN_SSHBOSS_IMPORT = 111
    const val INTENT_MAIN_SSHBOSS_EXPORT = 112
    const val INTENT_MAIN_PASSWORD_CSV_EXPORT = 113
    const val INTENT_MAIN_BACKUP_FOLDER = 114

    const val INTENT_BACKUP_OPEN_DOCUMENT_CRYPT = 202
    const val INTENT_BACKUP_SAVE_DOCUMENT_CRYPT = 203
    const val INTENT_AUTH_HARDWARE = 400
    const val INTENT_SETTINGS_BACKUP_LOCATION = 301
    const val INTENT_SETTINGS_PREFERENCES_EXPORT = 304
    const val INTENT_SETTINGS_PREFERENCES_IMPORT = 305

    // Shared-tools host handoff: action identifiers only, never secret data or authority.
    const val EXTRA_VAULT_TOOL_ACTION = "vault_tool_action"
    const val EXTRA_VAULT_TOOL_GENERATION = "vault_tool_generation"
    /** How many entries the vault held when the settings page was opened; display information only. */
    const val EXTRA_VAULT_ENTRY_COUNT = "vault_entry_count"
    /** Starts the hardware page on one of its own commands (enroll, remove, copy). */
    const val EXTRA_HARDWARE_PAGE_ACTION = "hardware_page_action"

    // Intent extras
    const val EXTRA_AUTH_MESSAGE = "message"
    const val EXTRA_AUTH_ALLOW_HARDWARE = "allow_hardware_unlock"

    /**
     * Why the unlock page ended without a key, for the frame behind it.
     *
     * Both are written by `AuthenticateActivity` and read by `MainActivity` through the shared
     * `UnlockRetryPolicy.frameFate`; an absent pair means the page did not get to say goodbye (the
     * system finished it, a prompt outlived it), which keeps the app open on the password page.
     */
    const val EXTRA_AUTH_DELIBERATE_EXIT = "auth_deliberate_exit"
    const val EXTRA_AUTH_DEAD_END = "auth_dead_end"

    const val EXTRA_BACKUP_PENDING_ACTION = "backup_pending_action"
    const val EXTRA_BACKUP_PENDING_REPLACE = "backup_pending_replace"

    /**
     * A row of the backups page whose flow lives in the vault screen (the page's own key). The
     * page finishes with this key instead of implementing the flow, and the vault screen answers it
     * exactly as it answers the tools-bar entry the row maps to.
     */
    const val EXTRA_BACKUP_PAGE_TOOL = "backup_page_tool"

    const val EXTRA_INTRO_FINISHED = "setup_finished"

    /** The settings page's About row asks the vault screen to open its About overlay. */
    const val EXTRA_SETTINGS_OPEN_ABOUT = "settings_open_about"
    /** The settings page's password-change row asks the vault screen to open its rekey dialog. */
    const val EXTRA_SETTINGS_OPEN_PASSWORD_CHANGE = "settings_open_password_change"

    // Encryption algorithms and definitions
    internal const val ALGORITHM_SYMMETRIC = "AES/GCM/NoPadding"

    const val ENCRYPTION_IV_LENGTH = 12 // 96-bit GCM nonce, also the salt length of andOTP PBKDF2 backups

    // Argon2id settings (RFC 9106 v1.3: 64 MiB memory, 3 passes, 4 lanes)
    const val ARGON2_MEMORY_KIB = 65536
    const val ARGON2_ITERATIONS = 3
    const val ARGON2_PARALLELISM = 4
    const val ARGON2_SALT_LENGTH = 16
    const val ARGON2_HASH_LENGTH = 32 // 256 bits: backups use all 32 bytes as an AES-256 key

    // PBKDF2 settings for importing andOTP password backups
    const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA1"
    const val PBKDF2_LENGTH = 256 // PBKDF2 output in bits: all 32 bytes are the AES key

    // Database files
    const val FILENAME_DATABASE = "secrets.dat"
    const val FILENAME_DATABASE_BACKUP = "secrets.dat.bck"

    // Backup files
    const val BACKUP_FILENAME_CRYPT = BackupExportNaming.ENCRYPTED_FIXED

    const val BACKUP_FILENAME_CRYPT_FORMAT = BackupExportNaming.ENCRYPTED_FORMAT

    const val BACKUP_MIMETYPE_CRYPT = "binary/aes"
}
