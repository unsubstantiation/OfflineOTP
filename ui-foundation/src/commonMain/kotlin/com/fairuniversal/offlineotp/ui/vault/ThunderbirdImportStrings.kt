package com.fairuniversal.offlineotp.ui.vault

/** Thunderbird preview policy wording; native adapters may provide translated overrides. */
class ThunderbirdImportStrings(
    val title: String = "Import Thunderbird CSV",
    val reading: String = "Reading Thunderbird CSV…",
    val failed: String = "Could not read Thunderbird CSV. Check that the file is a valid Thunderbird or Firefox login export.",
    val preparing: String = "Preparing Thunderbird CSV import…",
    val question: (Int) -> String = { count -> "Import $count email accounts from this Thunderbird CSV? Existing identical entries will be skipped." },
    val importAction: String = "Import",
    val close: String = "Close",
    val cancel: String = "Cancel"
)
