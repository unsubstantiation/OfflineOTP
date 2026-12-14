package com.fairuniversal.offlineotp.desktop.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.fairuniversal.offlineotp.Utilities.JvmOperationLock
import com.fairuniversal.offlineotp.ui.portable.CompletionDeliveryQueue
import java.awt.EventQueue
import kotlinx.coroutines.delay

/** Native event-loop adapter only. Common code owns one-shot delivery and retirement. */
internal class DesktopCompletionDelivery(
    private val schedule: (Runnable) -> Unit = EventQueue::invokeLater
) : AutoCloseable {
    private val queue = CompletionDeliveryQueue(JvmOperationLock())

    fun dispatch(task: Runnable, discard: () -> Unit = {}) {
        val ticket = queue.offer({ task.run() }, discard) ?: error("Completion owner is closed")
        try { schedule(Runnable { queue.deliver(ticket) }) }
        catch (_: Exception) {
            // The UI-side periodic drain owns fallback delivery. Never run UI effects here.
        }
    }

    fun drain() {
        check(EventQueue.isDispatchThread())
        while (queue.drainOne()) { /* consume each offered completion at most once */ }
    }

    override fun close() {
        check(EventQueue.isDispatchThread())
        queue.close()
    }
}

@Composable
internal fun rememberCompletionDelivery(owner: Any): DesktopCompletionDelivery {
    val delivery = remember(owner) { DesktopCompletionDelivery() }
    DisposableEffect(delivery) { onDispose { delivery.close() } }
    LaunchedEffect(delivery) {
        while (true) {
            delay(250)
            try { delivery.drain() }
            catch (error: Exception) {
                // Match native event-loop exception reporting; keep fallback delivery alive for
                // unrelated results. Individual operation owners retain adoption failure policy.
                val thread = Thread.currentThread()
                thread.uncaughtExceptionHandler?.uncaughtException(thread, error)
            }
        }
    }
    return delivery
}
