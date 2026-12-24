package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals

class RevealClockTest {
    private val none = emptyList<Long>()

    @Test fun aCardIsWithdrawnOnceItsTimeoutHasElapsedAndNotBefore() {
        val clock = RevealClock()
        clock.opened(1, 1_000)
        assertEquals(none, clock.expired(listOf(1), 15, 15_999))
        assertEquals(listOf(1L), clock.expired(listOf(1), 15, 16_000))
    }

    @Test fun zeroMeansTheCardStaysOpenAndALaterTimeoutStartsFromTheTickThatSeesIt() {
        val clock = RevealClock()
        clock.opened(1, 0)
        assertEquals(none, clock.expired(listOf(1), 0, 900_000))
        assertEquals(none, clock.expired(listOf(1), 30, 900_000))
        assertEquals(none, clock.expired(listOf(1), 30, 929_999))
        assertEquals(listOf(1L), clock.expired(listOf(1), 30, 930_000))
    }

    @Test fun aCardThatWasAlreadyRevealedGetsAFullAllowanceFromItsFirstTick() {
        val clock = RevealClock()
        assertEquals(none, clock.expired(listOf(7), 30, 5_000))
        assertEquals(none, clock.expired(listOf(7), 30, 34_999))
        assertEquals(listOf(7L), clock.expired(listOf(7), 30, 35_000))
    }

    @Test fun everyCardHasItsOwnClock() {
        val clock = RevealClock()
        clock.opened(1, 0); clock.opened(2, 20_000)
        assertEquals(listOf(1L), clock.expired(listOf(1, 2), 30, 30_000))
        assertEquals(listOf(2L), clock.expired(listOf(2), 30, 50_000))
    }

    @Test fun hidingACardForgetsItsClockSoRevealingItAgainStartsOver() {
        val clock = RevealClock()
        clock.opened(1, 0)
        assertEquals(none, clock.expired(none, 30, 10_000))
        assertEquals(none, clock.expired(listOf(1), 30, 31_000))
        assertEquals(listOf(1L), clock.expired(listOf(1), 30, 61_000))
        // Hide and reveal between two ticks is the same restart.
        clock.opened(1, 61_500)
        assertEquals(none, clock.expired(listOf(1), 30, 91_000))
    }

    @Test fun aCardBeingEditedIsHeldOpenAndGetsAFreshAllowanceAfterwards() {
        val clock = RevealClock()
        clock.opened(1, 0); clock.opened(2, 0)
        assertEquals(listOf(2L), clock.expired(listOf(1, 2), 30, 600_000, held = 1))
        assertEquals(none, clock.expired(listOf(1), 30, 629_999))
        assertEquals(listOf(1L), clock.expired(listOf(1), 30, 630_000))
    }

    @Test fun aClockSetBackwardsNeverExtendsTheAllowance() {
        val clock = RevealClock()
        clock.opened(1, 3_600_000)
        assertEquals(none, clock.expired(listOf(1), 30, 1_000))
        assertEquals(listOf(1L), clock.expired(listOf(1), 30, 31_000))
    }

    @Test fun clearingForgetsEveryCard() {
        val clock = RevealClock()
        clock.opened(1, 0); clock.clear()
        assertEquals(none, clock.expired(listOf(1), 30, 40_000))
        assertEquals("RevealClock(1 open)", clock.toString())
    }

    @Test fun storedValuesAreReadThroughTheOneSharedRange() {
        val clock = RevealClock()
        clock.opened(1, 0)
        assertEquals(none, clock.expired(listOf(1), 1, 4_999))
        assertEquals(listOf(1L), clock.expired(listOf(1), 1, 5_000))
        assertEquals(none, clock.expired(listOf(1), -5, 900_000))
    }
}
