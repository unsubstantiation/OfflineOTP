package com.fairuniversal.offlineotp.ui.vault

/**
 * The words the shared OTP code area adds around the digits themselves.
 *
 * Three of the four members are formatters because the old code glued them on in Kotlin:
 *
 * - `"${remainingSeconds}s"` — the unit suffix. Some languages write "s", some " sec", some nothing at all,
 *   and the number may need a space before the unit;
 * - `"Code " + token` and `"Previous token " + token` — accessibility descriptions built by prefixing a
 *   spoken-out digit string. A translation cannot put the words *after* the code if the words come first in
 *   code, and several languages will want them there.
 *
 * The digits are passed already spaced (`1 2 3 4 5 6`) by the caller, so a screen reader reads them one at a
 * time; that is a property of the code, not of the language.
 */
data class SharedCodeAreaStrings(
    val codeDescription: (String) -> String = { spaced -> "Code $spaced" },
    val previousTokenDescription: (String) -> String = { spaced -> "Previous token $spaced" },
    val secondsRemaining: (Int) -> String = { seconds -> "${seconds}s" },
    val pinRequired: String = "PIN required"
)
