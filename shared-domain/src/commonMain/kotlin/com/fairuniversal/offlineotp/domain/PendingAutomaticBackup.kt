package com.fairuniversal.offlineotp.domain

/** Non-secret durable retry state; fingerprints are keyed, never plaintext vault digests. */
data class PendingBackupMarker(val token: String, val before: String?)
data class PendingBackupStage(val marker: PendingBackupMarker, val previous: PendingBackupMarker?, val durable: Boolean)

interface PendingBackupStore {
    fun read(): PendingBackupMarker?
    /** Atomically replace both fields, or clear both for null. False means durability uncertain. */
    fun write(marker: PendingBackupMarker?): Boolean
}

/** Caller serializes persistence operations with vault mutation admission. Claims have their own
 * mutex so cancellation can release without taking the vault lock (and reversing lock order).
 * Platform storage/UUID capabilities do not decide retry, rollback or stale completion policy. */
class PendingBackupOwner(private val store: PendingBackupStore, private val claimsMutex: AutomaticBackupMutex,
    private val newToken: () -> String) {
    private val inFlight = mutableSetOf<String>()
    private val policy = BackupAutomationPolicy()
    private fun <T> claims(action: () -> T): T {
        claimsMutex.lock()
        return try { action() } finally { claimsMutex.unlock() }
    }
    fun read(): PendingBackupMarker? = store.read()
    fun claim(token: String): Boolean = store.read()?.token == token && claims { inFlight.add(token) }
    fun release(token: String) { claims { inFlight.remove(token) } }
    fun stage(before: String?): PendingBackupStage {
        val previous = store.read()
        val token = newToken()
        require(token.isNotEmpty() && token != previous?.token)
        val marker = PendingBackupMarker(token, previous?.before ?: if (previous == null) before else null)
        return PendingBackupStage(marker, previous, store.write(marker))
    }
    fun rollback(stage: PendingBackupStage) {
        if (store.read()?.token == stage.marker.token) store.write(stage.previous)
    }
    fun canDropReverted(marker: PendingBackupMarker, digest: String?): Boolean = policy.canDropReverted(
        store.read() == marker, marker.before, digest, claims { inFlight.any { it != marker.token } })
    fun complete(token: String) {
        val current = store.read() ?: return
        if (current.token == token) store.write(null)
        else if (policy.clearPriorDigest(false, current.before != null)) {
            // An older successful copy invalidates the original pre-change digest: newer work
            // must still be retried even if the vault later returns to its original contents.
            store.write(PendingBackupMarker(current.token, null))
        }
    }
    fun clear() { claims { inFlight.clear() }; store.write(null) }
}
