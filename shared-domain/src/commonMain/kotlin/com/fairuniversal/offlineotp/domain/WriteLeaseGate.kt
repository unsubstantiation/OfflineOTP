package com.fairuniversal.offlineotp.domain

/** Window-wide write authority across sessions. Native code supplies only synchronization.
 * A finished write keeps its lease through UI adoption. Delivery loss is NOT write cancellation:
 * recovery must lock/discard the old session before releasing a finished, unadopted write.
 */
class WriteLeaseGate(private val lock: OperationLock) {
    private var owner: Lease? = null
    private inline fun <T> locked(block: () -> T): T {
        lock.lock()
        return try { block() } finally { lock.unlock() }
    }
    val busy: Boolean get() = locked { owner != null }
    val recoveryRequired: Boolean get() = locked { owner?.let { it.lost && it.finished && !it.released } == true }
    fun acquire(): Lease? = locked {
        if (owner != null) null else Lease(this).also { owner = it }
    }
    fun <T> exclusive(rejected: T, operation: () -> T): T {
        val lease = acquire() ?: return rejected
        check(lease.start())
        return try { operation() } finally { lease.workerFinished(); lease.acknowledged() }
    }
    fun recoverAfterLock(sessionLocked: Boolean): Boolean = locked {
        val lease = owner ?: return@locked false
        if (!sessionLocked || !lease.lost || !lease.finished || lease.released) return@locked false
        lease.abandoned = true
        release(lease)
        true
    }
    private fun release(lease: Lease) {
        if (!lease.released) {
            lease.released = true
            if (owner === lease) owner = null
        }
    }
    class Lease internal constructor(private val gate: WriteLeaseGate) {
        internal var started = false
        internal var finished = false
        internal var abandoned = false
        internal var released = false
        internal var lost = false
        fun start(): Boolean = gate.locked {
            if (started || abandoned || released) false else { started = true; true }
        }
        fun workerFinished() = gate.locked {
            if (started && !finished) {
                finished = true
                if (abandoned) gate.release(this)
            }
        }
        fun acknowledged() = gate.locked { if (finished) gate.release(this) }
        fun deliveryLost() = gate.locked { if (!released) lost = true }
        fun abandon() = gate.locked {
            abandoned = true
            if (!started || finished) gate.release(this)
        }
    }
}
