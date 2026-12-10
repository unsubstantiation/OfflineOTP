package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class UnicodeWellFormedTest {
    @Test
    fun mirrorsTheDomainRule() {
        assertFalse(UnicodeWellFormed.hasUnpairedSurrogates("ordinary passphrase — 🔑"))
        assertTrue(UnicodeWellFormed.hasUnpairedSurrogates("abc\uD83D"))
        assertTrue(UnicodeWellFormed.hasUnpairedSurrogates("abc\uDC00"))
        assertFalse(UnicodeWellFormed.hasUnpairedSurrogates("😀😁\uD83D\uDE00"))
    }
}
