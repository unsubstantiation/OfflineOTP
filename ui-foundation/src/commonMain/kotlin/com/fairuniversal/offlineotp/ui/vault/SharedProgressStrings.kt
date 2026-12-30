package com.fairuniversal.offlineotp.ui.vault

/**
 * The three in-flight verbs the shared generic dialogs show while a host works.
 *
 * These dialogs take every other word from their caller — title, message, button labels — so they had nowhere to
 * put a value except a single hardcoded verb: `ForestText(text = "Saving…")` appeared in three of them and
 * `ForestText(text = "Working…")` in a fourth, each invisible to a caller-supplied `strings` parameter because there
 * wasn't one.
 *
 * One value for all four rather than one each, because these are verbs, not dialog chrome: the same action should
 * read the same way wherever it is reported. Screens that own a full dictionary (`SharedPasswordEntryStrings`,
 * `EmailDialogStrings`, …) still carry their own `saving`; folding those together is a separate question, because
 * a screen may want a more specific verb than "Saving…".
 *
 * [exporting] belongs here for the same reason even though its dialog has a value of its own: the verb is the
 * generic one.
 */
data class SharedProgressStrings(
    val working: String = "Working…",
    val saving: String = "Saving…",
    val exporting: String = "Exporting…"
)
