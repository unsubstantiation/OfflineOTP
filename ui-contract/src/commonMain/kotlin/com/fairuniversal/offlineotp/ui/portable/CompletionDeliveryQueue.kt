package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.OperationLock

/** One-shot completion ownership, independent of a native event loop. Producers may offer from
 * workers; only the UI consumer may deliver. Failure to schedule a wakeup does not lose a result
 * and must never repeat the underlying operation. Closing retires undelivered results explicitly.
 */
class CompletionDeliveryQueue(private val lock: OperationLock) {
    class Ticket internal constructor(internal val deliver: () -> Unit, internal val discard: () -> Unit)
    private val pending = mutableListOf<Ticket>()
    private var closed = false
    private inline fun <T> locked(block: () -> T): T {
        lock.lock()
        return try { block() } finally { lock.unlock() }
    }
    fun offer(deliver: () -> Unit, discard: () -> Unit): Ticket? = locked {
        if (closed) null else Ticket(deliver, discard).also { pending.add(it) }
    }
    /** Remove before invoking effects: duplicate wakeups and reentrant drains cannot adopt twice. */
    fun deliver(ticket: Ticket): Boolean {
        if (!locked { pending.remove(ticket) }) return false
        ticket.deliver()
        return true
    }
    fun drainOne(): Boolean {
        val ticket = locked { pending.firstOrNull() } ?: return false
        return deliver(ticket)
    }
    fun close() {
        val retired = locked {
            closed = true
            pending.toList().also { pending.clear() }
        }
        // Discard all owned results even if one native cleanup fails.
        var failure: Exception? = null
        retired.forEach { try { it.discard() } catch (error: Exception) { if (failure == null) failure = error } }
        failure?.let { throw it }
    }
}
