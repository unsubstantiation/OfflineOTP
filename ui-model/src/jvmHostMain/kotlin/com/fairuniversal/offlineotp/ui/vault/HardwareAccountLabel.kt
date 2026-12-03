package com.fairuniversal.offlineotp.ui.vault

/**
 * The one display rule for an account a security key lists, or a vault entry offered for copying.
 *
 * The issuer and the account name come from the key (or from a QR an entry was imported from), so
 * they are attacker-controlled strings: a bidi override or a line separator in them could reorder or
 * forge the row a destructive confirmation names. Three hosts spelled this rule themselves and had
 * already drifted — the phone joined `" / "`, truncated at 256 and fell back to a resource string, the
 * desktop joined `" — "`, truncated at 512 and had no fallback, and the Swift hosts join `" — "`
 * inline in three places, one of which does not even drop a blank part.
 *
 * What stays host-owned is the copy: [of] takes the text to show when nothing survives, because that
 * is a translated resource on Android and a literal on the desktop.
 */
object HardwareAccountLabel {
    /** Longest label this rule produces, before the host's unnamed fallback applies. */
    const val MAX_CHARS = 256

    /** Between the issuer and the account name, which the desktop and the Apple hosts already used. */
    const val SEPARATOR = " — "

    /**
     * Joins the non-blank parts with [SEPARATOR], replaces every control, line-separator and format
     * character with a space, and bounds the result to [MAX_CHARS] characters. [unnamed] is returned
     * when nothing printable remains, so a row is never blank.
     */
    fun of(issuer: String?, account: String?, unnamed: String): String {
        val joined = listOf(issuer, account)
            .mapNotNull { it?.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(SEPARATOR)
        val plain = joined.map { character ->
            when {
                character.isISOControl() -> ' '
                character == '\u2028' || character == '\u2029' -> ' '
                Character.getType(character) == Character.FORMAT.toInt() -> ' '
                else -> character
            }
        }.joinToString("").trim().take(MAX_CHARS).trimEnd()
        return plain.ifEmpty { unnamed }
    }

    /**
     * The label of a vault entry offered for copying to a key: the same account label plus the type
     * the key will hold, because HOTP advances its counter independently of the app's copy and the
     * user is about to choose between two entries that may look alike. [type] is the entry's own
     * protocol token (never a translated string), and an empty one simply adds nothing.
     */
    fun forCopy(issuer: String?, account: String?, type: String, unnamed: String): String {
        val base = of(issuer, account, unnamed)
        val token = type.trim()
        return if (token.isEmpty()) base else "$base ($token)"
    }
}
