package com.fairuniversal.offlineotp.Utilities

/**
 * One answer to "what does this stored token mean?", for a preference that another host, an Android
 * resource list or an older build may have written.
 *
 * The desktop read four display settings with `Enum.valueOf`, which accepts only the exact stored
 * spelling, while Android trimmed the value and ignored case. An exported Android document stores
 * `default`, `truncate`, `or` and `unsorted` — the lower-case values its list preferences and its
 * first-run defaults use — so an import into the desktop reported those keys as applied and then read
 * the fallback: the user's card layout, label display, tag rule and sort order silently did not move.
 *
 * Android has parsed these tokens this way for longer, with a comment recording the Turkish-locale
 * crash that came from uppercasing "single" before `valueOf`. [parse] is that rule in one place, so a
 * host cannot answer the question differently again. It is not a validator: callers that read key
 * material or a setting where a silent fallback would be a downgrade keep their own stricter read.
 */
object PreferenceTokens {
    fun <T : Enum<T>> parse(values: Array<T>, raw: String?, fallback: T): T =
        parseOrNull(values, raw) ?: fallback

    /**
     * The same rule for a caller that must not fall back silently — a stored list where an unknown
     * entry has to be dropped rather than replaced by a value the user never chose.
     */
    fun <T : Enum<T>> parseOrNull(values: Array<T>, raw: String?): T? {
        val token = raw?.trim().orEmpty()
        if (token.isEmpty()) return null
        for (value in values) if (value.name.equals(token, ignoreCase = true)) return value
        return null
    }
}
