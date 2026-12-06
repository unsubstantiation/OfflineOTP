package com.fairuniversal.offlineotp.ui.portable

/**
 * The words the four export surfaces show.
 *
 * `preferencesSection` is the one sentence a host decides for itself: which parts of *its* settings
 * a portable file carries. iOS imports display, sort order and auto-lock settings, which is why the
 * default says so and a host assigns its own line.
 */
class VaultExportStrings {
    var done: String = "Done"
    var cancel: String = "Cancel"
    var exportAction: String = "Export"

    var preferencesExportTitle: String = "Export preferences"
    var preferencesExportAction: String = "Choose destination"

    var preferencesImportTitle: String = "Import preferences?"
    var preferencesSection: String = "Portable iOS display, sort order and auto-lock settings."
    var preferencesNeverIncluded: String = "The vault, its password and its accounts are never included."
    var settingsCount: String = "Settings"
    var skippedCount: String = "Skipped"
    var applyAction: String = "Apply"

    var passwordsTitle: String = "Export browser passwords (plaintext)"
    var foreign: String = "Foreign"
    var archives: String = "Archives"
    fun group(position: Int, dialect: String, records: Int): String =
        "Group $position: $dialect — $records records"

    var archivesTitle: String = "Export password archive"
}
