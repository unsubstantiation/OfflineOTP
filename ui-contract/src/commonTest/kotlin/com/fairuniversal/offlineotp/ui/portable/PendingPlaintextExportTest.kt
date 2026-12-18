package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class PendingPlaintextExportTest {

    private fun bytes(value: Byte) = ByteArray(4) { value }

    @Test fun stageThenTakeHandsThePayloadOutExactlyOnce() {
        val pending = PendingPlaintextExport()
        val payload = bytes(7)
        pending.stage(payload, 42L)
        assertTrue(pending.staged)
        assertEquals(42L, pending.generation)

        val staged = pending.take()
        assertSame(payload, staged?.bytes)
        assertEquals(42L, staged?.generation)
        assertFalse(pending.staged)
        assertEquals(-1L, pending.generation)
        assertNull(pending.take())
    }

    @Test fun stagingAgainWipesThePayloadItReplaces() {
        val replaced = bytes(9)
        val pending = PendingPlaintextExport()
        pending.stage(replaced, 1L)
        pending.stage(bytes(3), 2L)
        // The one copy that did wipe here was SSH-BOSS; the other three exports did not.
        assertTrue(replaced.all { it == 0.toByte() }, "the replaced payload must be wiped")
        assertEquals(2L, pending.generation)
    }

    @Test fun clearWipesWithoutTaking() {
        val payload = bytes(5)
        val pending = PendingPlaintextExport()
        pending.stage(payload, 9L)
        pending.clear()
        assertTrue(payload.all { it == 0.toByte() })
        assertFalse(pending.staged)
        assertEquals(-1L, pending.generation)
        // Idempotent: a lock and a destroy both clear, in either order.
        pending.clear()
        assertFalse(pending.staged)
    }

    @Test fun takenBytesStayTheCallersToWipe() {
        val payload = bytes(4)
        val pending = PendingPlaintextExport()
        pending.stage(payload, 3L)
        val staged = pending.take()!!
        pending.clear()
        // Clearing after a take cannot wipe what the writer now owns.
        assertEquals(4.toByte(), staged.bytes[0])
        staged.bytes.fill(0)
    }

    @Test fun diagnosticsNeverCarryThePayload() {
        val pending = PendingPlaintextExport()
        pending.stage(bytes(1), 1L)
        assertFalse(pending.toString().contains("[1, 1, 1, 1]"))
        assertTrue(pending.toString().contains("staged=true"))
        assertFalse(pending.take().toString().contains("[1, 1"))
    }
}
