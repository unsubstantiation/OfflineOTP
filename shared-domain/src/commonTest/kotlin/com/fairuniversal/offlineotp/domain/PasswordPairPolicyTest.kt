package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PasswordPairPolicyTest {
    @Test fun authenticationBoundsMatchingAndUnicodeAreEnforced() {
        fun valid(a: String, b: String = a) = PasswordPairPolicy.valid(a, b, 8, 1024, false)
        assertFalse(valid("")); assertFalse(valid("1234567"))
        assertTrue(valid("12345678")); assertTrue(valid("x".repeat(1024)))
        assertFalse(valid("x".repeat(1025)))
        assertFalse(valid("12345678", "12345679"))
        assertFalse(valid("1234567\uD800")); assertFalse(valid("12345678", "1234567\uDC00"))
        assertTrue(valid("123456\uD83D\uDE00"))
    }
    @Test fun backupCanClearWithoutAcceptingMismatchedOrMalformedPairs() {
        assertTrue(PasswordPairPolicy.valid("", "", 0, 1024, true))
        assertTrue(PasswordPairPolicy.valid(" a ", " a ", 0, 1024, true))
        assertFalse(PasswordPairPolicy.valid("a", " a", 0, 1024, true))
        assertFalse(PasswordPairPolicy.valid("\uD800", "\uD800", 0, 1024, true))
    }
    @Test fun invalidBoundsAndEmptyDisallowedFailClosed() {
        assertFalse(PasswordPairPolicy.valid("", "", 0, 1024, false))
        assertFalse(PasswordPairPolicy.valid("a", "a", -1, 1024, true))
        assertFalse(PasswordPairPolicy.valid("a", "a", 8, 7, true))
    }
}
