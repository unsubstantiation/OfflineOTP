package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UnicodeSurrogatesTest {
    @Test
    fun ordinaryPasswordsPass() {
        assertFalse(UnicodeSurrogates.hasUnpairedSurrogates(""))
        assertFalse(UnicodeSurrogates.hasUnpairedSurrogates("correct horse battery staple"))
        assertFalse(UnicodeSurrogates.hasUnpairedSurrogates("pässwörd-🔑-✨-ßß"))
        assertFalse(UnicodeSurrogates.hasUnpairedSurrogates("emoji with text: fij2 😀 end"))
    }

    @Test
    fun unpairedHighSurrogateIsRejected() {
        assertTrue(UnicodeSurrogates.hasUnpairedSurrogates("abc\uD800"))
        assertTrue(UnicodeSurrogates.hasUnpairedSurrogates("\uD801\uD802"))
        assertTrue(UnicodeSurrogates.hasUnpairedSurrogates("fine \uD83D end"))
    }

    @Test
    fun unpairedLowSurrogateIsRejected() {
        assertTrue(UnicodeSurrogates.hasUnpairedSurrogates("abc\uDC00"))
        assertTrue(UnicodeSurrogates.hasUnpairedSurrogates("😀\uDC00trail"))
    }

    @Test
    fun adjacentWellFormedPairsPass() {
        assertFalse(UnicodeSurrogates.hasUnpairedSurrogates("😀😁😄"))
        assertFalse(UnicodeSurrogates.hasUnpairedSurrogates("\uD83D\uDE00\uD83D\uDE01"))
    }
}
