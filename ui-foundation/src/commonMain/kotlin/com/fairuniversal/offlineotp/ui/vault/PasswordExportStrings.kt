package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared browser-password CSV snapshot chooser.
 *
 * Two members are formatters rather than sentences glued together in code:
 *
 * - [excludedLine] takes the two counts of what is *not* in the export. The old code interpolated them into
 *   one English sentence mid-string, which fixed the order of the two counts and the word "and" between them;
 * - [groupLabel] takes the position, the browser name and the record count. "Group 2: Chrome — 41 records"
 *   has three movable parts and a separator a translation may not want; the browser name is host data.
 *
 * `records` is deliberately the same word for every count: it was copied from the pre-migration label and this
 * slice only moved the wording. Fixing "1 records" needs plural resources, which is a separate change.
 */
data class PasswordExportStrings(
    val title: String = "Export browser passwords",
    val note: String = "Choose one snapshot group. Groups keep their original CSV columns to avoid losing data. Hidden and filtered-out records are included. Reopen Export to save another group. CSV files contain plaintext secrets; treat cells as untrusted data, not spreadsheet formulas.",
    val excludedLine: (Int, Int) -> String = { records, archives ->
        "Excluded: $records non-browser password records and $archives password archives. Other entry types are not included."
    },
    val empty: String = "No compatible browser passwords to export.",
    val groupLabel: (Int, String, Int) -> String = { number, browser, count ->
        "Group $number: $browser — $count records"
    },
    val cancel: String = "Cancel"
)
