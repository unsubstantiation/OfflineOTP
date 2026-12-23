package com.fairuniversal.offlineotp.ui.vault

/** Thunderbird preview policy wording; native adapters may provide translated overrides. */
class ThunderbirdImportStrings(
    val title: String = "Import Thunderbird credentials",
    val reading: String = "Reading Thunderbird CSV…",
    val failed: String = "Could not read Thunderbird CSV. Check that the file is a valid Thunderbird or Firefox login export.",
    val preparing: String = "Preparing Thunderbird CSV import…",
    val question: (Int) -> String = { count -> "$count email credentials ready. Import merges them into the current vault; identical entries are skipped." },
    val importAction: String = "OK",
    val close: String = "Close",
    val cancel: String = "Cancel"
)
