package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The numbers every build's countdown is drawn from.
 *
 * These assertions look like restating the constants, and that is the point: the values are a
 * product decision (a 30-second step, an 8-second warning), so a change to one has to be a change
 * here, in the open, rather than a stray edit in whichever host happened to hold a copy.
 */
class OtpTimingTest {

    @Test
    fun totpStepIsThirtySeconds() {
        assertEquals(30, OtpTiming.PERIOD_SECONDS)
        assertEquals(30, OtpTiming.periodSeconds())
        assertEquals(30_000L, OtpTiming.periodMillis())
    }

    @Test
    fun motpStepIsTenSeconds() {
        assertEquals(10, OtpTiming.MOTP_STEP_SECONDS)
        assertEquals(10, OtpTiming.motpStepSeconds())
    }

    @Test
    fun warningWindowIsEightSeconds() {
        assertEquals(8, OtpTiming.EXPIRY_WARNING_SECONDS)
        assertEquals(8_000L, OtpTiming.warningMillis())
    }

    @Test
    fun warningWindowFitsInsideTheStep() {
        assertTrue(OtpTiming.EXPIRY_WARNING_SECONDS < OtpTiming.PERIOD_SECONDS)
        assertTrue(OtpTiming.EXPIRY_WARNING_SECONDS > 0)
    }

    @Test
    fun expiredWindowIsNegativeWhenHighlightingIsOff() {
        assertEquals(OtpTiming.EXPIRY_WARNING_SECONDS, OtpTiming.expiringSeconds(highlight = true))
        assertEquals(-1, OtpTiming.expiringSeconds(highlight = false))
    }
}
