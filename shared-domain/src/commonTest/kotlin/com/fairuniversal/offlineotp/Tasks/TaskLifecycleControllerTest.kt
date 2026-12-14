package com.fairuniversal.offlineotp.Tasks

import com.fairuniversal.offlineotp.domain.OperationLock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TaskLifecycleControllerTest {
    /** Deliberately non-reentrant: generation revocation must not reacquire the native lock. */
    private class Lock : OperationLock {
        var held = false
        override fun lock() { check(!held); held = true }
        override fun unlock() { check(held); held = false }
    }
    private fun controller() = TaskLifecycleController(7, Lock())

    @Test fun completedValueIsClaimedOnceAndNeverCancelledAfterDelivery() {
        val task = controller()
        assertEquals(TaskStart.STARTED, task.start())
        assertEquals(TaskStart.ALREADY_SUBMITTED, task.start())
        assertTrue(task.complete(TaskCompletion.VALUE))
        assertFalse(task.complete(TaskCompletion.FAILURE))
        assertTrue(task.claimDelivery())
        assertTrue(task.deliveryConsumed())
        assertFalse(task.claimDelivery())
        assertFalse(task.cancel(TaskCancellation.EXPLICIT))
    }

    @Test fun cancellationBeforeStartKeepsItsReasonAndDeliversOnce() {
        val task = controller()
        assertTrue(task.cancel(TaskCancellation.EXPLICIT))
        task.observeGeneration(8)
        assertEquals(TaskCancellation.EXPLICIT, (task.snapshot() as TaskState.Cancelled).reason)
        assertEquals(TaskStart.CANCELED, task.start())
        assertFalse(task.complete(TaskCompletion.VALUE))
        assertTrue(task.claimDelivery())
        assertFalse(task.claimDelivery())
    }

    @Test fun generationChangeRetiresUnconsumedCompletionWithoutNestedLocking() {
        val task = controller()
        assertEquals(TaskStart.STARTED, task.start())
        assertTrue(task.complete(TaskCompletion.VALUE))
        task.observeGeneration(8)
        assertEquals(TaskCancellation.SESSION_REVOKED, (task.snapshot() as TaskState.Cancelled).reason)
        assertTrue(task.claimDelivery())
        assertTrue(task.deliveryConsumed())
    }
}
