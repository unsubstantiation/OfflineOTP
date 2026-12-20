package com.fairuniversal.offlineotp.Utilities

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Grouping is tested where the shared rule lives (`jvm-adapters` `PortableCodeFormatTest` and
 * `TokenDisplayTest`); this object only turns a counter into digits.
 */
class TokenFormatTest {
    @Test
    fun countersKeepTheirLeadingZeros() {
        assertEquals("000123", TokenFormat.formatTokenString(123, 6))
        assertEquals("123456", TokenFormat.formatTokenString(123456, 6))
        // A counter longer than the declared digit count is shown as it is, never cut.
        assertEquals("1234567", TokenFormat.formatTokenString(1234567, 6))
    }
}
