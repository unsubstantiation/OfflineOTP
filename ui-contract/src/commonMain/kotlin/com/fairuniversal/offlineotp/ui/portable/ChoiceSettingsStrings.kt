package com.fairuniversal.offlineotp.ui.portable

/** Choice-settings wording; a host maps each to its own catalogue. */
class ChoiceSettingsStrings(
    val title: String,
    val introduction: String = "",
    val save: String = "OK",
    val cancel: String = "Cancel",
    val saveFailed: String = "Could not save settings. Please try again.",
    val requirements: String = ChoiceSettingsDefaults.AUTO_BACKUP_REQUIREMENTS
)

/** Default English wording of the choice-settings schemas themselves, held where a host can replace it. */
object ChoiceSettingsDefaults {
    const val BLACK_AUTO_TITLE: String = "Black theme in automatic mode"
    const val SPECIAL_FEATURES_INTRODUCTION: String =
        "Enable the special features? They add screenshot support and a KeyStore reset option."
    const val BACKUP_RETENTION_TITLE: String = "Automatic backup retention"
    const val BACKUP_RETENTION_INTRODUCTION: String =
        "Only this app's automatic backups are pruned. Manual exports and other files are kept."
    const val AUTO_BACKUP_REQUIREMENTS: String =
        "Configure an encrypted backup destination and password before enabling automatic backups."
}
