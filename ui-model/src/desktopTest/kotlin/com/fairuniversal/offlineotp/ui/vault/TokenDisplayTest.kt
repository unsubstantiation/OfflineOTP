package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableCodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Token grouping and step arithmetic. These are the rules the two existing clients implemented
 * separately (Android's progress bar, Swing's token colouring), so they are pinned here.
 */
class TokenDisplayTest {

    @Test
    fun anUnchosenSizeStillMeansTheDefaultSize() {
        // A fresh desktop used to split 6- and 8-digit codes into halves and leave other codes whole,
        // which disagreed with the phone and the iPhone about the same code.
        assertEquals("123 456", TokenDisplay.group("123456"))
        assertEquals("12 345 678", TokenDisplay.group("12345678"))
        assertEquals("1 234 567", TokenDisplay.group("1234567"))
        assertEquals("7B CDF", TokenDisplay.group("7BCDF"))
        assertEquals("1 234", TokenDisplay.group("1234"))
    }

    @Test
    fun theConfiguredSizeWinsAndZeroMeansUngrouped() {
        assertEquals("1234 5678", TokenDisplay.group("12345678", chunkSize = 4))
        assertEquals("12 34 56", TokenDisplay.group("123456", chunkSize = 2))
        assertEquals("12345678", TokenDisplay.group("12345678", chunkSize = 0))
        assertEquals("123456", TokenDisplay.group("123456", group = false))
    }

    @Test
    fun everyHostGroupsTheSameCodeTheSameWay() {
        for (code in listOf("123456", "1234567", "12345678", "7BCDF", "693ae2", "1", "")) {
            assertEquals(PortableCodeFormat.grouped(code, PortableCodeFormat.DEFAULT_GROUP_SIZE),
                TokenDisplay.group(code))
        }
    }

    @Test
    fun aFreshStepReportsTheWholeStep() {
        assertEquals(30, TokenDisplay.remainingSeconds(30, 0L))
        assertEquals(30, TokenDisplay.remainingSeconds(30, 999L))
        assertEquals(30, TokenDisplay.remainingSeconds(30, 30_000L))
    }

    @Test
    fun remainingSecondsCountsDownInsideTheStep() {
        assertEquals(29, TokenDisplay.remainingSeconds(30, 1_000L))
        assertEquals(1, TokenDisplay.remainingSeconds(30, 29_000L))
        assertEquals(20, TokenDisplay.remainingSeconds(30, 10_000L))
    }

    @Test
    fun motpUsesItsOwnStep() {
        assertEquals(10, TokenDisplay.remainingSeconds(10, 0L))
        assertEquals(1, TokenDisplay.remainingSeconds(10, 9_000L))
    }

    @Test
    fun aClockThatMovesBackwardsStaysInsideTheStep() {
        assertEquals(1, TokenDisplay.remainingSeconds(30, -1_000L))
        assertEquals(30, TokenDisplay.remainingSeconds(30, -30_000L))
    }

    @Test
    fun aZeroStepHasNoCountdown() {
        assertEquals(0, TokenDisplay.remainingSeconds(0, 5_000L))
        assertEquals(0.0f, TokenDisplay.progress(0, 5_000L))
    }

    @Test
    fun progressStaysWithinTheStep() {
        assertEquals(1.0f, TokenDisplay.progress(30, 0L))
        assertEquals(0.5f, TokenDisplay.progress(30, 15_000L))
        assertTrue(TokenDisplay.progress(30, 29_999L) > 0f)
        assertFalse(TokenDisplay.progress(30, 5_000L) > 1.0f)
    }
}
