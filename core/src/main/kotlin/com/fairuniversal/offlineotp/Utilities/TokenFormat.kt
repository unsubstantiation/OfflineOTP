package com.fairuniversal.offlineotp.Utilities

import java.text.NumberFormat
import java.util.Locale

/**
 * Pure-JVM number formatting, free of any Android dependency so it can live in the shared core.
 *
 * Grouping is *not* here: a code's grouping is display policy that the Apple host needs too, so it
 * lives once in `ui-contract` `PortableCodeFormat.grouped` and both JVM hosts call it (the Android
 * [Tools] facade and `TokenDisplay`). This object only formats a counter into digits.
 */
object TokenFormat {
    /** Formats the token with leading zeros (without grouping separators). */
    @JvmStatic
    fun formatTokenString(token: Int, digits: Int): String {
        val numberFormat = NumberFormat.getInstance(Locale.ENGLISH)
        numberFormat.minimumIntegerDigits = digits
        numberFormat.isGroupingUsed = false

        return numberFormat.format(token)
    }
}
