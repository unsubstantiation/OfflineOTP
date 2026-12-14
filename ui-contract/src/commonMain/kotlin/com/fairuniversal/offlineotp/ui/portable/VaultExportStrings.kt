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
    var preferencesUnreadable: String = VaultSentences.controller.preferencesUnreadable
    var preferencesWrongPlatform: (String, String) -> String = { source, target ->
        "That preferences file was exported from $source and cannot be imported on $target."
    }

    var archivePreparationFailed: String = "Could not prepare password archives for export."
    var passwordPreparationFailed: String = "Could not prepare browser passwords for export."
    var sshBossExportFailed: String = "Export failed. No entries were removed. Check the selection, password and destination; a partial file may remain."
    var noBrowserPasswords: String = "No browser passwords could be exported."
    var noArchives: String = "There are no stored password archives in this vault."
    var noSshBossCandidates: String = "There are no SSH keys or password entries in this vault."
    var passwordsTitle: String = "Export browser passwords (plaintext)"
    var foreign: String = "Foreign"
    var archives: String = "Archives"
    fun group(position: Int, dialect: String, records: Int): String =
        "Group $position: $dialect — $records records"

    var archivesTitle: String = "Export password archive"
}
