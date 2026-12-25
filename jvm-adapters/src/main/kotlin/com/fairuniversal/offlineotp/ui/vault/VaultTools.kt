package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.VaultSurfaceCatalogue

/**
 * Secondary actions, as dispatch keys only.
 *
 * What the tools menu shows, in what order, under which heading and in which words is no longer
 * this enum's business: the menu is the shared snapshot projection
 * (`VaultSettingsSurfaces.toolGroups`, the same one iOS renders), so labels have one catalogue
 * ([com.fairuniversal.offlineotp.ui.portable.VaultSettingsStrings]) and availability is the
 * snapshot's `unavailable` set (docs/ui-convergence-plan.md, DV-08/DV-09/C4). This enum keeps the
 * upper-case keys the JVM hosts dispatch with, and the callback each key runs.
 */
enum class VaultTool {
    BACKUPS,
    IMPORT_URI, SCAN_QR, IMPORT_QR_IMAGE, IMPORT_PASSWORDS, IMPORT_EMAIL, IMPORT_THUNDERBIRD, IMPORT_SSHBOSS,
    AUTOMATIC_BACKUP, EXPORT_ARCHIVES, EXPORT_PASSWORDS, EXPORT_EMAIL, EXPORT_THUNDERBIRD, EXPORT_ENCRYPTED, RESTORE_ENCRYPTED, EXPORT_SSHBOSS,
    ENROLL_HARDWARE_UNLOCK, REMOVE_HARDWARE_UNLOCK, HARDWARE_COPY, HARDWARE_OATH, STORAGE_LOCATION, CHANGE_PASSWORD, CARD_LAYOUT, SEARCH_FIELDS, HIDE_ISSUER, QUICK_UNLOCK, AUTO_LOCK, BACKUP_TIMESTAMP, EXPORT_PREFERENCES, IMPORT_PREFERENCES, APPEARANCE, LANGUAGE, SETTINGS, ABOUT;

    /** The shared page key for this tool (the lower-case vocabulary of the settings/backups pages). */
    fun pageKey(): String = VaultSurfaceCatalogue.pageKey(name) ?: name.lowercase()

    private fun callback(actions: VaultActions): (() -> Unit)? = when (this) {
        BACKUPS -> actions.onOpenBackups
        AUTOMATIC_BACKUP -> actions.onAutomaticBackup
        IMPORT_URI -> actions.onImportUri
        SCAN_QR -> actions.onScanQr
        IMPORT_QR_IMAGE -> actions.onImportQrImage
        IMPORT_PASSWORDS -> actions.onImportPasswords
        IMPORT_EMAIL -> actions.onImportEmail
        IMPORT_THUNDERBIRD -> actions.onImportThunderbird
        IMPORT_SSHBOSS -> actions.onImportSshBoss
        EXPORT_SSHBOSS -> actions.onExportSshBoss
        EXPORT_ARCHIVES -> actions.onExportArchives
        EXPORT_PASSWORDS -> actions.onExportPasswords
        EXPORT_EMAIL -> actions.onExportEmail
        EXPORT_THUNDERBIRD -> actions.onExportThunderbird
        EXPORT_ENCRYPTED -> actions.onExportEncrypted
        RESTORE_ENCRYPTED -> actions.onRestoreEncrypted
        ENROLL_HARDWARE_UNLOCK -> actions.onEnrollHardwareUnlock
        REMOVE_HARDWARE_UNLOCK -> actions.onRemoveHardwareUnlock
        HARDWARE_COPY -> actions.onHardwareCopy
        HARDWARE_OATH -> actions.onHardwareOath
        STORAGE_LOCATION -> actions.onStorageLocation
        CHANGE_PASSWORD -> actions.onChangePassword
        CARD_LAYOUT -> actions.onConfigureLayout
        SEARCH_FIELDS -> actions.onConfigureSearchFields
        HIDE_ISSUER -> actions.onToggleHideIssuer
        IMPORT_PREFERENCES -> actions.onImportPreferences
        EXPORT_PREFERENCES -> actions.onExportPreferences
        APPEARANCE -> actions.onConfigureAppearance
        LANGUAGE -> actions.onConfigureLanguage
        QUICK_UNLOCK -> actions.onQuickUnlock
        AUTO_LOCK -> actions.onConfigureAutoLock
        BACKUP_TIMESTAMP -> actions.onToggleBackupTimestamp
        SETTINGS -> actions.onOpenSettings
        ABOUT -> actions.onOpenAbout
    }
    fun invoke(actions: VaultActions) { callback(actions)?.invoke() }

    companion object {
        /**
         * The page keys of the tools [actions] does not wire, for the settings snapshot's
         * `unavailable` set: an unwired JVM callback draws its row disabled on the page and
         * keeps it out of the tools menu, exactly as an iOS `unavailableSettingsRows` entry
         * does (DV-09/C4). Presence of a callback is never the menu's availability rule any
         * more — it is only how a host states, in snapshot terms, what it cannot do.
         */
        fun unavailablePageKeys(actions: VaultActions): Set<String> =
            values().filter { it.callback(actions) == null }.map { it.pageKey() }.toSet()
    }
}
