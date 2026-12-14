package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.OperationLock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class CompletionDeliveryQueueTest {
    private fun queue() = CompletionDeliveryQueue(object : OperationLock {
        override fun lock() {}
        override fun unlock() {}
    })

    @Test fun fallbackAndLateWakeupCannotDeliverTwice() {
        val queue = queue()
        var delivered = 0
        var discarded = 0
        val ticket = queue.offer({ delivered++ }, { discarded++ })!!
        // Native wakeup was rejected. Only UI fallback drains the retained completion.
        assertEquals(0, delivered)
        assertTrue(queue.drainOne())
        assertFalse(queue.deliver(ticket))
        assertFalse(queue.drainOne())
        queue.close()
        assertEquals(1, delivered)
        assertEquals(0, discarded)
    }

    @Test fun closeRetiresResultsAndRejectsFutureOwnership() {
        val queue = queue()
        var delivered = 0
        var discarded = 0
        val ticket = queue.offer({ delivered++ }, { discarded++ })!!
        queue.close()
        queue.close()
        assertFalse(queue.deliver(ticket))
        assertNull(queue.offer({ delivered++ }, { discarded++ }))
        assertEquals(0, delivered)
        assertEquals(1, discarded)
    }

    @Test fun reentrantCloseRetiresOtherResultsNotCurrentAdoption() {
        val queue = queue()
        var delivered = 0
        var discarded = 0
        queue.offer({ delivered++; queue.close() }, { error("already transferred") })
        queue.offer({ error("retired") }, { discarded++ })
        assertTrue(queue.drainOne())
        assertFalse(queue.drainOne())
        assertEquals(1, delivered)
        assertEquals(1, discarded)
    }

    @Test fun failedCleanupStillRetiresEveryResult() {
        val queue = queue()
        var discarded = 0
        queue.offer({}, { error("native cleanup failure") })
        queue.offer({}, { discarded++ })
        assertFailsWith<IllegalStateException> { queue.close() }
        assertEquals(1, discarded)
        assertFalse(queue.drainOne())
    }
}
