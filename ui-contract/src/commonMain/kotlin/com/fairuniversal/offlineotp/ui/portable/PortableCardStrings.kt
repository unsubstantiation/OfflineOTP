package com.fairuniversal.offlineotp.ui.portable

/**
 * The words a card draws for itself: its two stand-in labels, the counter line's noun, the archive
 * line, the countdown sentence, and the three accessibility descriptions a card's buttons carry.
 *
 * These are the sentences [PortableCardText], [PortableCardDetail], [PortableCodeFormat] and
 * [portableCardContent] put on screen, collected in one value so a host can hand in its own. The
 * defaults are the English those files used to spell, so a host that assigns nothing renders what it
 * rendered before.
 *
 * Each presentation receives a value explicitly; no session or locale mutates a global switch.
 *
 * The descriptions are functions because the entry's name goes inside them, and a language decides
 * where. What is not here: command keys (`"copy"`, `"reveal"`), the codes the host sends back, and
 * `PortableCardText.counter`'s one format — that is a shape, not a sentence.
 */
data class PortableCardStrings(
    /** Shown while an mOTP entry has no PIN, the only thing a PIN-less card can say. */
    val pinRequired: String = "PIN required",
    /** Shown for an OTP entry whose code is not available yet. */
    val noCode: String = "No code yet",
    /** The word the counter line starts with. */
    val counter: String = "Counter",
    /** A password archive has no site; the card says what it is and how large. */
    val archive: (Int) -> String = { bytes -> "Password archive ($bytes bytes)" },
    /** The "no countdown at all" choice in the reveal-timeout picker. */
    val stayVisible: String = "Stay visible until hidden",
    /** The countdown sentence, singular and plural, because that pair belongs to the language. */
    val secondsLeft: (Int) -> String = { seconds -> if (seconds == 1) "1 second left" else "$seconds seconds left" },
    /** What a button does, for a screen reader: the button's own label, then the entry it acts on. */
    val commandDescription: (String, String) -> String = { label, title -> "$label for $title" },
    val moveUp: (String) -> String = { title -> "Move $title up" },
    val moveDown: (String) -> String = { title -> "Move $title down" },
    val revealDescription: (String) -> String = { title -> "Show or hide the code for $title" },
    /** Command identities remain untranslated; only the labels passed to the renderer change. */
    val commandWord: (VaultCardCommandWord) -> String = { it.fallback },
    /** Localized custom token-period label; the Android resource catalogue is the source on all hosts. */
    val customPeriod: (Int) -> String = { seconds -> "$seconds s" },
)
