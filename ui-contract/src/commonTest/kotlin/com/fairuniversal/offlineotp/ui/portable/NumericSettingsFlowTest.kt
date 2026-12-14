package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NumericSettingsFlowTest {
    private class Port : NumericSettingsPort {
        var epoch = 1L
        var active = true
        var succeeds = true
        var writes = 0
        var saved = -1
        var duringWrite: () -> Unit = {}
        override fun generation() = epoch
        override fun authorized() = active
        override fun read() = 30
        override fun save(value: Int): Boolean {
            writes++; saved = value; duringWrite()
            return succeeds
        }
    }
    private fun flow(port: Port) = NumericSettingsFlow(NumericSettingsSchema.REVEAL_TIMEOUT, port,
        NumericSettingsStrings("Reveal timeout", "Seconds"))

    @Test fun openingAndInvalidInputsNeverWriteAndBothBoundsAreAccepted() {
        val port = Port(); val flow = flow(port)
        assertEquals("30", flow.draft); assertEquals(0, port.writes)
        for (bad in listOf("", "abc", "4", "61", "1.5", "2147483648", " 5", "5 ", "9".repeat(21))) {
            assertFalse(flow.valid(bad)); assertFalse(flow.submit(bad))
        }
        assertEquals(0, port.writes)
        assertTrue(flow.submit("5")); assertEquals(5, port.saved)
        assertFalse(flow.submit("60")); assertEquals(1, port.writes)
        assertTrue(this.flow(port).submit("60")); assertEquals(60, port.saved)
    }

    @Test fun failuresAndExceptionsRetainExactDraftForRetry() {
        for (throwing in listOf(false, true)) {
            val port = Port().also { it.succeeds = false }; val flow = flow(port)
            if (throwing) port.duringWrite = { error("disk unavailable") }
            assertFalse(flow.submit("005")); assertEquals("005", flow.draft)
            assertTrue(flow.error.isNotEmpty())
            port.succeeds = true; port.duringWrite = {}
            assertTrue(flow.submit(flow.draft)); assertEquals(5, port.saved); assertEquals(2, port.writes)
        }
    }

    @Test fun closeAndAuthorityChangesBeforeOrDuringWriteCannotComplete() {
        for (during in listOf(false, true)) for (reason in 0..2) {
            val port = Port().also { it.succeeds = false }; val flow = flow(port)
            val revoke = { when (reason) { 0 -> flow.close(); 1 -> { port.epoch++; Unit }; else -> { port.active = false } } }
            if (during) port.duringWrite = revoke else revoke()
            assertFalse(flow.submit("20")); assertEquals(if (during) 1 else 0, port.writes)
            assertEquals("", flow.error)
        }
    }

    @Test fun reentrantSubmitCannotWriteTwice() {
        val port = Port(); val flow = flow(port)
        port.duringWrite = { assertFalse(flow.submit("10")) }
        assertTrue(flow.submit("20")); assertEquals(1, port.writes); assertEquals(20, port.saved)
    }
}
