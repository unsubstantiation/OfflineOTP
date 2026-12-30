package com.fairuniversal.offlineotp.ui.portable

/**
 * The keys a host and the contract use to name an open dialog, in one place.
 *
 * `PortableVaultController.open(key:)` takes a plain string and every host answers it with its own
 * dispatch — on the iPhone, `VaultCoordinator.buildSurfaceState(_:)`. A mistyped or forgotten key does not
 * fail: the host opens a surface it cannot build and the user sees nothing, which is why these names are
 * declared rather than spelled at each site.
 *
 * What belongs here is only the *name*. The words a surface shows are the catalogues
 * ([VaultSurfaceStrings] and the `*Strings` values it holds), the row ids a surface carries are the
 * host's own, and the codes a host sends back are behaviour — none of those are keys and none of them
 * belong in this file. [ALL] is what a guard compares a host's dispatch against, so adding a surface
 * means naming it here first.
 *
 * The desktop and Android hosts do not use this protocol: each builds its own dialogs from the shared
 * declarations. The iPhone is the host that builds [PortableVaultController] and answers these keys.
 */
object VaultSurfaceKeys {
    // Card display.
    const val CARD_LAYOUT = "cardLayout"
    const val SEARCH_INCLUDES = "searchIncludes"
    const val AUTO_LOCK = "autoLock"

    // Settings and backup.
    const val SETTINGS = "settings"
    const val APPEARANCE = "appearance"
    const val BACKUPS = "backups"
    const val BACKUP_EXPORT_DIALOG = "backupExportDialog"
    const val AUTOMATIC_BACKUP = "automaticBackup"
    const val BACKUP_RETENTION = "backupRetention"
    const val STORAGE_LOCATION = "storageLocation"

    // Entry editing and per-entry actions.
    const val EDITOR = "editor"
    /** The add-OTP QR-tool menu: OTPs are added by QR codes only, so the add button opens this menu. */
    const val ADD_OTP_MENU = "addOtpMenu"
    const val DELETE = "delete"
    const val PIN_EDIT = "pinEdit"
    const val COUNTER_EDIT = "counterEdit"
    const val THUMBNAIL_EDIT = "thumbnailEdit"
    const val QR = "qr"
    /** The same QR surface, opened while the editor stays behind it. */
    const val QR_FROM_EDIT = "qrFromEdit"

    // Vault-wide secrets and keys.
    const val PASSWORD_CHANGE = "passwordChange"
    const val PASSWORD_CREATE = "passwordCreate"
    const val PASSWORD_EXPORT = "passwordExport"
    const val PASSWORD_IMPORT_CHOICE = "passwordImportChoice"
    const val ARCHIVE_EXPORT = "archiveExport"
    const val PLAINTEXT_EXPORT_CONFIRM = "plaintextExportConfirm"
    const val BIOMETRIC_ENABLE = "biometricEnable"

    // Mail accounts.
    const val EMAIL_EDIT = "emailEdit"
    const val EMAIL_PASSWORD_EDIT = "emailPasswordEdit"
    const val EMAIL_SETTINGS_EDIT = "emailSettingsEdit"
    const val EMAIL_EDITOR = "emailEditor"
    const val FAIR_EMAIL_IMPORT = "fairEmailImport"
    const val FAIR_EMAIL_EXPORT_SELECT = "fairEmailExportSelect"
    const val THUNDERBIRD_CONFIRM = "thunderbirdConfirm"
    const val THUNDERBIRD_EXPORT_SELECT = "thunderbirdExportSelect"

    // Interchange and hardware.
    const val URI_IMPORT = "uriImport"
    const val MIGRATION_REVIEW = "migrationReview"
    const val RESTORE = "restore"
    const val SSHBOSS_IMPORT = "sshBossImport"
    const val SSHBOSS_EXPORT = "sshBossExport"
    const val HARDWARE_ENROLL = "hardwareEnroll"
    const val HARDWARE_REMOVE = "hardwareRemove"
    const val HARDWARE_OATH = "hardwareOath"
    const val HARDWARE_SEED_COPY = "hardwareSeedCopy"

    // Preferences interchange and About.
    const val PREFS_EXPORT_CONFIRM = "prefsExportConfirm"
    const val PREFS_CONFIRM = "prefsConfirm"
    const val ABOUT = "about"

    /** Every surface a host may be asked to open. */
    val ALL: Set<String> = setOf(
        CARD_LAYOUT, SEARCH_INCLUDES, AUTO_LOCK,
        SETTINGS, APPEARANCE, BACKUPS, BACKUP_EXPORT_DIALOG, AUTOMATIC_BACKUP, BACKUP_RETENTION, STORAGE_LOCATION,
        EDITOR, DELETE, PIN_EDIT, COUNTER_EDIT, THUMBNAIL_EDIT, QR, QR_FROM_EDIT, ADD_OTP_MENU,
        PASSWORD_CHANGE, PASSWORD_CREATE, PASSWORD_EXPORT, PASSWORD_IMPORT_CHOICE, ARCHIVE_EXPORT, PLAINTEXT_EXPORT_CONFIRM,
        BIOMETRIC_ENABLE,
        EMAIL_EDIT, EMAIL_PASSWORD_EDIT, EMAIL_SETTINGS_EDIT, EMAIL_EDITOR,
        FAIR_EMAIL_IMPORT, FAIR_EMAIL_EXPORT_SELECT, THUNDERBIRD_CONFIRM, THUNDERBIRD_EXPORT_SELECT,
        URI_IMPORT, MIGRATION_REVIEW, RESTORE, SSHBOSS_IMPORT, SSHBOSS_EXPORT,
        HARDWARE_ENROLL, HARDWARE_REMOVE, HARDWARE_OATH, HARDWARE_SEED_COPY,
        PREFS_EXPORT_CONFIRM, PREFS_CONFIRM, ABOUT,
    )

    /** Surfaces that hold a live hardware session and must be told when they are left. */
    val HARDWARE: Set<String> = setOf(HARDWARE_OATH, HARDWARE_ENROLL, HARDWARE_REMOVE, HARDWARE_SEED_COPY)

    /** Surfaces holding bytes or a preview that are discarded when the user leaves them. */
    val IMPORTS: Set<String> = setOf(
        RESTORE, FAIR_EMAIL_IMPORT, PASSWORD_IMPORT_CHOICE, THUNDERBIRD_CONFIRM, PREFS_CONFIRM,
    )

    /** True when [key] names a surface a host is expected to know how to build. */
    fun isKnown(key: String): Boolean = key in ALL
}
