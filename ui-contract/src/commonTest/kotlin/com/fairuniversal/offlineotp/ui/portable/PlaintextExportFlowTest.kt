package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class PlaintextExportFlowTest {
    private fun confirmation() = PlaintextExportFlow(PlaintextExportPhase.CONFIRM).apply { assertTrue(bind(4)) }
    @Test fun selectionIsBoundedCopiedAndConfirmedOnce() {
        val flow = PlaintextExportFlow(PlaintextExportPhase.SELECT)
        assertTrue(flow.bind(4))
        assertFalse(flow.bind(4))
        assertFalse(flow.choose(setOf(-1, 3), 3, 4, true))
        assertFalse(flow.choose(setOf(0), 3, 5, true))
        val input = mutableSetOf(0, 2, 9)
        assertTrue(flow.choose(input, 3, 4, true))
        input.clear()
        assertEquals(setOf(0, 2), flow.selectedIndices)
        assertEquals(PlaintextExportPhase.CONFIRM, flow.phase)
        assertFalse(flow.choose(setOf(1), 3, 4, true))
    }
    @Test fun writeNeedsOneAuthorizedPreparationAndOutcomeIsTerminal() {
        for (outcome in PlaintextExportOutcome.entries) {
            val flow = confirmation()
            assertFalse(flow.beginWrite(4, true))
            assertNotNull(flow.prepare({ 4 }, { true }) { byteArrayOf(7) })
            assertNull(flow.prepare({ 4 }, { true }) { fail("duplicate prepare") })
            assertTrue(flow.beginWrite(4, true))
            assertFalse(flow.beginWrite(4, true))
            assertTrue(flow.complete(outcome, 4, true))
            assertEquals(outcome.name, flow.phase.name)
            assertFalse(flow.complete(PlaintextExportOutcome.SAVED, 4, true))
        }
    }
    @Test fun serializerReentryIsExcludedBeforeAuthorityCallbacks() {
        val flow = confirmation()
        var calls = 0
        val bytes = flow.prepare({ 4 }, {
            calls++
            assertNull(flow.prepare({ 4 }, { true }) { fail("reentered") })
            true
        }) {
            assertNull(flow.prepare({ 4 }, { true }) { fail("serializer reentry") })
            byteArrayOf(1)
        }
        assertNotNull(bytes)
        assertEquals(2, calls)
    }
    @Test fun revokedPreparedBytesAreWipedAndCannotWrite() {
        for (close in listOf(false, true)) {
            val flow = confirmation()
            var epoch = 4L
            val bytes = byteArrayOf(1, 2)
            assertNull(flow.prepare({ epoch }, { true }) {
                if (close) flow.close() else epoch++
                bytes
            })
            assertTrue(bytes.all { it == 0.toByte() })
            assertFalse(flow.beginWrite(epoch, true))
        }
    }
    @Test fun serializerFailureAndStaleCompletionNeverReportSuccess() {
        val failed = confirmation()
        assertNull(failed.prepare({ 4 }, { true }) { throw IllegalStateException("serialize") })
        assertEquals(PlaintextExportPhase.FAILED, failed.phase)
        val flow = confirmation()
        flow.prepare({ 4 }, { true }) { byteArrayOf() }
        assertTrue(flow.beginWrite(4, true))
        assertFalse(flow.complete(PlaintextExportOutcome.SAVED, 5, true))
        flow.close()
        assertFalse(flow.complete(PlaintextExportOutcome.SAVED, 4, true))
        assertEquals(PlaintextExportPhase.WRITING, flow.phase)
    }
}
