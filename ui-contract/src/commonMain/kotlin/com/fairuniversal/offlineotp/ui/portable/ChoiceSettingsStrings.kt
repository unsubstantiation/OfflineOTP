package com.fairuniversal.offlineotp.ui.portable

/** Choice-settings wording; a host maps each to its own catalogue. */
class ChoiceSettingsStrings(
    val title: String,
    val introduction: String = "",
    val save: String = "OK",
    val cancel: String = "Cancel",
    val saveFailed: String = "Could not save settings. Please try again.",
    val requirements: String = ChoiceSettingsDefaults.AUTO_BACKUP_REQUIREMENTS,
    /** Beside an option this system cannot carry out. */
    val unavailable: String = BooleanSettingsText.SYSTEM_DECIDES.fallback
)

/** Default English wording of the choice-settings schemas themselves, held where a host can replace it. */
object ChoiceSettingsDefaults {
    const val BACKUP_RETENTION_TITLE: String = "Keep automatic backups"
    const val BACKUP_RETENTION_INTRODUCTION: String =
        "Delete the oldest automatic backups once this many are in the backup folder. Only backups this app " +
            "wrote automatically are removed, never your own exports. Off keeps everything."
    const val AUTO_BACKUP_INTRODUCTION: String = "Create a new encrypted backup after entries are added or edited"
    const val AUTO_BACKUP_REQUIREMENTS: String =
        "Configure an encrypted backup destination and password before enabling automatic backups."
}
