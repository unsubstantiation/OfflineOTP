package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AutoLockFlowTest {
    private class Port : AutoLockPort {
        var epoch = 1L
        var active = true
        var writes = 0
        var activations = 0
        var succeeds = true
        var duringWrite: () -> Unit = {}
        override fun generation() = epoch
        override fun authorized() = active
        override fun persist(seconds: Int, relockOnBackground: Boolean): Boolean {
            writes++
            duringWrite()
            return succeeds
        }
        override fun activate(seconds: Int, relockOnBackground: Boolean): Boolean {
            assertTrue(writes > 0)
            activations++
            return true
        }
    }

    @Test fun customCurrentValueAndRetryArePreserved() {
        val port = Port().also { it.succeeds = false }
        val flow = AutoLockFlow(port, 45, false)
        assertFalse(flow.submit(45, true))
        assertTrue(flow.failed)
        assertEquals(0, port.activations)
        port.succeeds = true
        assertTrue(flow.submit(45, true))
        assertEquals(2, port.writes)
        assertEquals(1, port.activations)
        assertFalse(flow.submit(45, false))
    }

    @Test fun unofferedValuesNeverReachStorage() {
        val port = Port()
        val flow = AutoLockFlow(port, 45, false)
        assertFalse(flow.submit(-1, false))
        assertFalse(flow.submit(46, false))
        assertEquals(0, port.writes)
    }

    @Test fun closedOrReplacedOrExpiredSubmissionCannotActivate() {
        for (invalidate in 0..2) {
            val port = Port()
            val flow = AutoLockFlow(port, 45, false)
            port.duringWrite = {
                when (invalidate) {
                    0 -> flow.close()
                    1 -> port.epoch++
                    else -> port.active = false
                }
            }
            assertFalse(flow.submit(45, true))
            assertEquals(1, port.writes)
            assertEquals(0, port.activations)
        }
    }

    @Test fun throwingWriteDoesNotActivateAndRemainsRetryable() {
        val port = Port()
        val flow = AutoLockFlow(port, 45, false)
        port.duringWrite = { error("disk unavailable") }
        assertFalse(flow.submit(45, true))
        assertEquals(0, port.activations)
        port.duringWrite = {}
        assertTrue(flow.submit(45, true))
    }
}
