package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class WriteRecoveryFlowTest {
    private class Port : WriteRecoveryPort {
        var held = true
        var finishedLost = true
        var locked = false
        var releases = 0
        var locks = 0
        var duringLock: () -> Unit = {}
        override fun busy() = held
        override fun recoveryRequired() = finishedLost
        override fun lockSession() { locks++; duringLock(); locked = true }
        override fun sessionLocked() = locked
        override fun recoverAfterLock(): Boolean {
            check(locked && finishedLost)
            releases++; held = false
            return true
        }
    }

    @Test fun runningWriteCannotBeRecoveredOrRetried() {
        val port = Port().also { it.finishedLost = false }
        assertEquals(WriteRecoveryDecision.WAIT, WriteRecoveryFlow().check(port))
        assertEquals(0, port.locks)
        assertEquals(0, port.releases)
    }

    @Test fun recoveryLocksSessionBeforeReleasingAuthority() {
        val port = Port()
        val flow = WriteRecoveryFlow()
        port.duringLock = { assertEquals(0, port.releases); assertFalse(port.locked) }
        assertEquals(WriteRecoveryDecision.RELOAD_REQUIRED, flow.check(port))
        assertEquals(1, port.releases)
        assertEquals(WriteRecoveryDecision.READY, flow.check(port))
        assertEquals(1, port.locks)
    }

    @Test fun reentrantRecoveryCannotReleaseTwice() {
        val port = Port()
        val flow = WriteRecoveryFlow()
        port.duringLock = { assertEquals(WriteRecoveryDecision.WAIT, flow.check(port)) }
        assertEquals(WriteRecoveryDecision.RELOAD_REQUIRED, flow.check(port))
        assertEquals(1, port.releases)
    }

    @Test fun failedLockOrChangedRecoveryFactsRemainFailClosed() {
        for (throwing in listOf(true, false)) {
            val port = Port()
            port.duringLock = { if (throwing) error("lock failed") else port.finishedLost = false }
            assertEquals(WriteRecoveryDecision.WAIT, WriteRecoveryFlow().check(port))
            assertEquals(0, port.releases)
        }
    }
}
