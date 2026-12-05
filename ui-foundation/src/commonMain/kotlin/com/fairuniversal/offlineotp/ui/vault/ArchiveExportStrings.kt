package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared password-archive export chooser.
 *
 * [archiveLine] is a formatter with two arguments: the number and the stored label. The number is positional
 * ("Archive 3") and the label is user data, so a translation can put them in either order — concatenating
 * `"Archive ${index + 1}: $label"` in code fixed the order and the separator in English.
 */
data class ArchiveExportStrings(
    val title: String = "Export password archive",
    val note: String = "Choose one stored archive. Hidden and filtered-out archives are included. Export restores the exact imported bytes, without encryption, conversion or sanitization. Treat exported contents as untrusted data; do not execute spreadsheet formulas or scripts.",
    val empty: String = "No password archives to export.",
    val archiveLine: (Int, String) -> String = { index, label -> "Archive $index: $label" },
    val cancel: String = "Cancel"
)
