package com.fairuniversal.offlineotp.ui.vault

/** Secondary actions, ordered and grouped without retaining callbacks or session data. */
enum class VaultTool(val group: Group) {
    BACKUPS(Group.BACKUP),
    IMPORT_URI(Group.IMPORT), IMPORT_PASSWORDS(Group.IMPORT), IMPORT_EMAIL(Group.IMPORT), IMPORT_THUNDERBIRD(Group.IMPORT), IMPORT_SSHBOSS(Group.IMPORT),
    AUTOMATIC_BACKUP(Group.BACKUP), EXPORT_ARCHIVES(Group.BACKUP), EXPORT_PASSWORDS(Group.BACKUP), EXPORT_EMAIL(Group.BACKUP), EXPORT_THUNDERBIRD(Group.BACKUP), EXPORT_ENCRYPTED(Group.BACKUP), RESTORE_ENCRYPTED(Group.BACKUP), EXPORT_SSHBOSS(Group.BACKUP),
    ENROLL_HARDWARE_UNLOCK(Group.SETTINGS), REMOVE_HARDWARE_UNLOCK(Group.SETTINGS), HARDWARE_COPY(Group.SETTINGS), HARDWARE_OATH(Group.SETTINGS), STORAGE_LOCATION(Group.SETTINGS), CHANGE_PASSWORD(Group.SETTINGS), CARD_LAYOUT(Group.SETTINGS), SEARCH_FIELDS(Group.SETTINGS), HIDE_ISSUER(Group.SETTINGS), AUTO_LOCK(Group.SETTINGS), BACKUP_TIMESTAMP(Group.SETTINGS), EXPORT_PREFERENCES(Group.SETTINGS), IMPORT_PREFERENCES(Group.SETTINGS), APPEARANCE(Group.SETTINGS), LANGUAGE(Group.SETTINGS), SETTINGS(Group.SETTINGS), ABOUT(Group.SETTINGS);

    enum class Group { IMPORT, BACKUP, SETTINGS }

    fun label(strings: VaultStrings): String = when (this) {
        BACKUPS -> strings.backupsPage
        AUTOMATIC_BACKUP -> strings.automaticBackup
        IMPORT_URI -> strings.importUri
        IMPORT_PASSWORDS -> strings.importPasswords
        IMPORT_EMAIL -> strings.importEmail
        IMPORT_THUNDERBIRD -> strings.importThunderbird
        IMPORT_SSHBOSS -> strings.importSshBoss
        EXPORT_SSHBOSS -> strings.exportSshBoss
        EXPORT_ARCHIVES -> strings.exportArchives
        EXPORT_PASSWORDS -> strings.exportPasswords
        EXPORT_EMAIL -> strings.exportEmail
        EXPORT_THUNDERBIRD -> strings.exportThunderbird
        EXPORT_ENCRYPTED -> strings.exportEncrypted
        RESTORE_ENCRYPTED -> strings.restoreEncrypted
        ENROLL_HARDWARE_UNLOCK -> strings.enrollHardwareUnlock
        REMOVE_HARDWARE_UNLOCK -> strings.removeHardwareUnlock
        HARDWARE_COPY -> strings.hardwareCopy
        HARDWARE_OATH -> strings.hardwareOath
        STORAGE_LOCATION -> strings.storageLocation
        CHANGE_PASSWORD -> strings.changePassword
        CARD_LAYOUT -> strings.cardLayout
        SEARCH_FIELDS -> strings.searchFields
        HIDE_ISSUER -> strings.hideIssuer
        IMPORT_PREFERENCES -> strings.importPreferences
        EXPORT_PREFERENCES -> strings.exportPreferences
        APPEARANCE -> strings.appearance
        LANGUAGE -> strings.language
        AUTO_LOCK -> strings.autoLock
        BACKUP_TIMESTAMP -> strings.backupTimestamp
        SETTINGS -> strings.settingsAction
        ABOUT -> strings.aboutApp
    }
    private fun callback(actions: VaultActions): (() -> Unit)? = when (this) {
        BACKUPS -> actions.onOpenBackups
        AUTOMATIC_BACKUP -> actions.onAutomaticBackup
        IMPORT_URI -> actions.onImportUri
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
        AUTO_LOCK -> actions.onConfigureAutoLock
        BACKUP_TIMESTAMP -> actions.onToggleBackupTimestamp
        SETTINGS -> actions.onOpenSettings
        ABOUT -> actions.onOpenAbout
    }
    fun invoke(actions: VaultActions) { callback(actions)?.invoke() }
    companion object {
        fun available(actions: VaultActions): List<VaultTool> = values().filter { it.callback(actions) != null }
    }
}
