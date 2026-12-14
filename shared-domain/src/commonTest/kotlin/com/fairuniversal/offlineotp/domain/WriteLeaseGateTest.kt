package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WriteLeaseGateTest {
    private fun gate() = WriteLeaseGate(object : OperationLock {
        override fun lock() {}
        override fun unlock() {}
    })

    @Test fun lostDeliveryCannotRecoverBeforeFinishAndSessionLock() {
        val gate = gate()
        val lease = gate.acquire()!!
        assertTrue(lease.start())
        lease.deliveryLost()
        assertFalse(gate.recoveryRequired)
        assertFalse(gate.recoverAfterLock(true))
        assertNull(gate.acquire())
        lease.workerFinished()
        assertTrue(gate.recoveryRequired)
        assertFalse(gate.recoverAfterLock(false))
        assertTrue(gate.busy)
        assertTrue(gate.recoverAfterLock(true))
        assertFalse(gate.busy)
        assertFalse(gate.recoverAfterLock(true))
        val next = gate.acquire()!!
        lease.acknowledged()
        lease.abandon()
        assertTrue(gate.busy)
        next.abandon()
        assertFalse(gate.busy)
    }

    @Test fun abandonedRunningWriteRetainsAuthorityUntilWorkerFinishes() {
        val gate = gate()
        val lease = gate.acquire()!!
        assertTrue(lease.start())
        lease.abandon()
        assertTrue(gate.busy)
        assertNull(gate.acquire())
        lease.workerFinished()
        assertFalse(gate.busy)
    }

    @Test fun normalDeliveryRetainsAuthorityThroughAdoption() {
        val gate = gate()
        val lease = gate.acquire()!!
        assertTrue(lease.start())
        lease.workerFinished()
        assertTrue(gate.busy)
        assertFalse(gate.recoveryRequired)
        lease.acknowledged()
        assertFalse(gate.busy)
    }
}
