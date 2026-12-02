package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.OperationHandoff
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The handoff every hardware operation crosses: one input, one result, one cancellation.
 *
 * These are the rules four desktop controllers used to implement privately, so a regression here is
 * a lost key or a code delivered after its screen closed.
 */
class PortableOperationHandoffTest {
    private class Input(var pin: CharArray, var wiped: Int = 0)

    private fun handoff(
        rejected: MutableList<String> = mutableListOf(),
        input: Input = Input("1234".toCharArray())
    ) = OperationHandoff<Input, String>(
        input,
        JvmOperationLock(),
        wipe = { it.wiped++; it.pin.fill(' ') },
        discard = { rejected.add(it) }
    )

    @Test
    fun theWorkerTakesItsInputExactlyOnce() {
        val input = Input("1234".toCharArray())
        val handoff = handoff(input = input)
        assertEquals("1234", String(handoff.take()!!.pin))
        assertNull(handoff.take())
        assertEquals(0, input.wiped)
    }

    @Test
    fun aResultIsOfferedAndDeliveredExactlyOnce() {
        val handoff = handoff()
        assertTrue(handoff.offer("code"))
        assertFalse(handoff.offer("other"))
        assertEquals("code", handoff.takeResult())
        assertNull(handoff.takeResult())
    }

    @Test
    fun aCanceledOperationWipesItsInputAndReleasesItsResult() {
        val rejected = mutableListOf<String>()
        val input = Input("1234".toCharArray())
        val handoff = handoff(rejected, input)
        handoff.cancel()
        // The worker may still finish; the refused result is released here, not by the host.
        assertFalse(handoff.offer("late"))
        assertNull(handoff.takeResult())
        assertNull(handoff.take())
        assertEquals(1, input.wiped)
        assertTrue(handoff.isCanceled())
        assertEquals(listOf("late"), rejected)
    }

    @Test
    fun aSecondOfferReleasesTheDuplicateInsteadOfQueueingIt() {
        val rejected = mutableListOf<String>()
        val handoff = handoff(rejected)
        assertTrue(handoff.offer("first"))
        assertFalse(handoff.offer("duplicate"))
        assertEquals(listOf("duplicate"), rejected)
        assertEquals("first", handoff.takeResult())
    }

    @Test
    fun aCanceledOperationReleasesAResultNobodyCanAdopt() {
        val rejected = mutableListOf<String>()
        val handoff = handoff(rejected)
        assertTrue(handoff.offer("offered"))
        handoff.cancel()
        assertEquals(listOf("offered"), rejected)
        assertNull(handoff.takeResult())
    }

    @Test
    fun aDeliveredResultIsNotReleasedByALaterCancel() {
        val rejected = mutableListOf<String>()
        val handoff = handoff(rejected)
        handoff.offer("delivered")
        assertEquals("delivered", handoff.takeResult())
        handoff.cancel()
        assertTrue(rejected.isEmpty())
    }

    @Test
    fun cancellationIsIdempotentSoDoubleCancelsCannotWipeTwice() {
        val input = Input("1234".toCharArray())
        val handoff = handoff(input = input)
        handoff.cancel()
        handoff.cancel()
        assertEquals(1, input.wiped)
    }

    @Test
    fun aTakenInputIsNotWipedByCancellation() {
        val input = Input("1234".toCharArray())
        val handoff = handoff(input = input)
        val taken = handoff.take()!!
        handoff.cancel()
        // The worker owns it now; wiping from here would clear a buffer another thread is using.
        assertEquals(0, input.wiped)
        assertEquals("1234", String(taken.pin))
        taken.pin.fill(' ')
    }

    @Test
    fun theHandoffNeverPrintsItsContents() {
        assertEquals("OperationHandoff(redacted)", handoff().toString())
    }

    /** A host that shares one lock between the handoff and its own state must not deadlock. */
    @Test
    fun aHostSuppliedLockIsReleasedOnEveryReturnPath() {
        val lock = JvmOperationLock()
        val handoff = OperationHandoff<String, String>("secret", lock, wipe = {}, discard = {})
        assertTrue(handoff.offer("result"))
        assertEquals("result", handoff.takeResult())
        assertFalse(handoff.offer("again"))
        handoff.cancel()
        // Re-entering proves every path released the lock.
        assertNull(handoff.take())
        assertTrue(handoff.isCanceled())
    }
}
