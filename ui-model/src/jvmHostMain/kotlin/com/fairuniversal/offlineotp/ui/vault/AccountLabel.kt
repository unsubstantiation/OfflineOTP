package com.fairuniversal.offlineotp.ui.vault

/**
 * The one display rule for an account name that came from outside the vault.
 *
 * The issuer and the account name come from a security key, a QR, or an imported CSV, so they are
 * attacker-controlled strings: a bidi override or a line separator in them could reorder or forge the
 * row a destructive confirmation names, or forge an extra line in a list of imported accounts. Five
 * copies of this rule had drifted: the phone's hardware page joined `" / "`, truncated at 256 and fell
 * back to a resource string; the desktop's OATH form joined `" — "`, truncated at 512 and had no
 * fallback; the phone's import preview *removed* control characters, cut at 100 and did not treat the
 * Unicode line/paragraph separators at all; and the desktop's email and Thunderbird export pickers
 * joined `" — "` without any character replacement, in lists where picking the wrong row exports the
 * wrong account. The Swift hosts join inline and are recorded as mirrors instead.
 *
 * What stays host-owned is the copy: [of] takes the text to show when nothing printable survives,
 * because that is a translated resource on Android and a literal on the desktop.
 */
object AccountLabel {
    /** Longest label this rule produces by default, before the host's unnamed fallback applies. */
    const val MAX_CHARS = 256

    /** Between the issuer and the account name, which the desktop and the Apple hosts already used. */
    const val SEPARATOR = " — "

    /**
     * Joins the non-blank parts with [SEPARATOR], dropping a part that repeats the previous one (an
     * entry whose issuer and label are the same word reads better once), replaces every control,
     * line-separator and format character with a space, and bounds the result to [maxChars]
     * characters. [unnamed] is returned when nothing printable remains, so a row is never blank.
     */
    fun of(issuer: String?, account: String?, unnamed: String, maxChars: Int = MAX_CHARS): String {
        val joined = listOf(issuer, account)
            .mapNotNull { it?.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(SEPARATOR)
        val plain = joined.map { character ->
            when {
                character.isISOControl() -> ' '
                character == '\u2028' || character == '\u2029' -> ' '
                Character.getType(character) == Character.FORMAT.toInt() -> ' '
                else -> character
            }
        }.joinToString("").trim().take(maxChars.coerceAtLeast(1)).trimEnd()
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
