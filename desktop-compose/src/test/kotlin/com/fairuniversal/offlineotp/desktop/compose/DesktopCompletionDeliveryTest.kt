package com.fairuniversal.offlineotp.desktop.compose

import java.awt.EventQueue
import java.util.concurrent.RejectedExecutionException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopCompletionDeliveryTest {
    @Test fun rejectedWakeupRetainsCompletionUntilUiFallback() {
        val delivery = DesktopCompletionDelivery { throw RejectedExecutionException() }
        var calls = 0
        var onUi = false
        delivery.dispatch(Runnable { calls++; onUi = EventQueue.isDispatchThread() })
        assertEquals(0, calls)
        EventQueue.invokeAndWait {
            delivery.drain(); delivery.drain(); delivery.close()
        }
        assertEquals(1, calls)
        assertTrue(onUi)
    }

    @Test fun delayedWakeupCannotDeliverAfterFallbackOrClose() {
        val wakeups = arrayListOf<Runnable>()
        val delivery = DesktopCompletionDelivery { wakeups.add(it) }
        var calls = 0
        var discarded = 0
        delivery.dispatch(Runnable { calls++ })
        EventQueue.invokeAndWait { delivery.drain() }
        delivery.dispatch(Runnable { error("closed completion delivered") }, { discarded++ })
        EventQueue.invokeAndWait {
            delivery.close()
            wakeups.forEach { it.run() }
            delivery.drain()
        }
        assertEquals(1, calls)
        assertEquals(1, discarded)
    }
}
