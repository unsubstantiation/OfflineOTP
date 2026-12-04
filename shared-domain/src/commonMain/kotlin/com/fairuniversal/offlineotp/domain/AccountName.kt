package com.fairuniversal.offlineotp.domain

/**
 * The one display rule for an account name that came from outside the vault.
 *
 * The issuer and the account name come from a security key, a QR, or an imported CSV, so they are
 * attacker-controlled: a bidi override or a line separator can reorder the row a destructive
 * confirmation names, or forge an extra line in a list of accounts about to be imported. The rule had
 * been written six times with five different answers — `" / "` against `" — "`, deleting characters
 * against replacing them, 100 against 256 against 512 characters, and two of the copies replaced
 * nothing at all. The Swift-side copy used to be the careful one (it walked code points, so the
 * supplementary-plane format characters were caught); the JVM copies walked `Char`s, where a surrogate
 * pair reads as [CharCategory.SURROGATE] and an invisible format character inside it passed straight
 * through.
 *
 * This lives in the common module because both the JVM frame layer and the Apple preview need it: the
 * hardware rows, the copy pickers, the desktop export pickers and the Google-export import preview all
 * call [of]. What stays host-owned is [unnamed], the text shown when nothing printable survives.
 *
 * Character policy, applied per code point:
 *  * format characters, non-whitespace control characters and the supplementary-plane invisible
 *    ranges are **removed** — they are invisible, so deleting them shows the same name;
 *  * whitespace controls, line separators and paragraph separators become a **space**, because those
 *    are real word breaks and deleting them would silently merge two words.
 */
object AccountName {
    /** Longest name this rule produces by default, before the host's unnamed fallback applies. */
    const val MAX_CHARS = 256

    /** Between the issuer and the account name, which the desktop and the Apple hosts already used. */
    const val SEPARATOR = " — "

    /**
     * Joins the non-blank parts with [SEPARATOR], dropping a part that repeats the previous one (an
     * entry whose issuer and label are the same word reads better once), sanitises the result and
     * bounds it to [maxChars] characters without splitting a surrogate pair. [unnamed] is returned
     * when nothing printable remains, so a row is never blank.
     */
    fun of(issuer: String?, account: String?, unnamed: String, maxChars: Int = MAX_CHARS): String {
        val joined = listOf(issuer, account)
            .mapNotNull { it?.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(SEPARATOR)
        val plain = truncate(sanitize(joined), maxChars.coerceAtLeast(1))
        return plain.ifEmpty { unnamed }
    }

    /**
     * [of] with the default bound, for a host that cannot hand a Kotlin default argument across the
     * language boundary: the Apple app calls this rather than carrying a bound (and the join, and the
     * character policy) of its own. Same rule, same policy, same [MAX_CHARS].
     */
    fun named(issuer: String?, account: String?, unnamed: String): String = of(issuer, account, unnamed)

    /**
     * The label of a vault entry offered for copying to a key: the same name plus the type the key
     * will hold, because HOTP advances its counter independently of the app's copy and the user is
     * about to choose between two entries that may look alike. [type] is the entry's own protocol
     * token (never a translated string), and an empty one simply adds nothing.
     */
    fun forCopy(issuer: String?, account: String?, type: String, unnamed: String): String {
        val base = of(issuer, account, unnamed)
        val token = type.trim()
        return if (token.isEmpty()) base else "$base ($token)"
    }

    /** Applies the character policy above and trims the ends. */
    fun sanitize(text: String): String {
        val out = StringBuilder(text.length)
        var index = 0
        while (index < text.length) {
            val char = text[index]
            if (char.isHighSurrogate()) {
                if (index + 1 >= text.length || !text[index + 1].isLowSurrogate()) { index++; continue }
                val low = text[index + 1]
                val codePoint = 0x10000 + ((char.code - 0xd800) shl 10) + (low.code - 0xdc00)
                if (!isSupplementalInvisible(codePoint)) out.append(char).append(low)
                index += 2
                continue
            }
            if (!char.isLowSurrogate()) {
                when (char.category) {
                    CharCategory.CONTROL -> if (char.isWhitespace()) out.append(' ')
                    CharCategory.LINE_SEPARATOR, CharCategory.PARAGRAPH_SEPARATOR -> out.append(' ')
                    CharCategory.FORMAT -> Unit
                    else -> out.append(char)
                }
            }
            index++
        }
        return out.toString().trim()
    }

    /** Bounds [text] to [maxChars] without leaving half a surrogate pair, then trims the cut. */
    fun truncate(text: String, maxChars: Int): String {
        if (text.length <= maxChars) return text.trimEnd()
        var end = maxChars
        if (end > 0 && text[end - 1].isHighSurrogate()) end--
        return text.substring(0, end).trimEnd()
    }

    /**
     * Invisible characters outside the basic plane: Egyptian hieroglyph format controls, shorthand
     * format controls, musical symbol format controls, the language tag and tag characters, and the
     * two Kaithi/Duployan format marks. Kotlin's per-[Char] categories read these as surrogates.
     */
    private fun isSupplementalInvisible(codePoint: Int): Boolean =
        codePoint == 0x110bd || codePoint == 0x110cd || codePoint in 0x13430..0x1343f ||
            codePoint in 0x1bca0..0x1bca3 || codePoint in 0x1d173..0x1d17a ||
            codePoint == 0xe0001 || codePoint in 0xe0020..0xe007f
}
