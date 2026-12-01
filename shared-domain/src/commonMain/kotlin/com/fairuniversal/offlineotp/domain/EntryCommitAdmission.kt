package com.fairuniversal.offlineotp.domain

/** One serialized persistence operation's publication authority. No keys, entries or callbacks
 * retained. The host must serialize begin/write/complete with session mutation; checks cannot
 * undo IO already performed. A stale successful write must never publish into another session.
 */
class EntryCommitAdmission private constructor(private val generation: Long, private val revision: Long) {
    private var pending = true
    fun current(currentGeneration: Long, currentRevision: Long, permitted: Boolean): Boolean =
        pending && permitted && currentGeneration == generation && currentRevision == revision
    fun complete(currentGeneration: Long, currentRevision: Long, permitted: Boolean): Boolean {
        if (!pending) return false
        pending = false
        return permitted && currentGeneration == generation && currentRevision == revision
    }
    fun cancel() { pending = false }
    override fun toString() = "EntryCommitAdmission(redacted)"
    companion object {
        fun begin(generation: Long, revision: Long, permitted: Boolean): EntryCommitAdmission? =
            if (!permitted || generation < 0 || revision !in 0 until Long.MAX_VALUE) null
            else EntryCommitAdmission(generation, revision)
    }
}

enum class EntryPersistenceDecision { SAVED, FAILED, RECOVERY_REQUIRED, STALE }
class EntryCommitState(val generation: Long, val revision: Long, val permitted: Boolean)
interface EntryCommitPort {
    @Throws(Exception::class) fun state(): EntryCommitState
    @Throws(Exception::class) fun persist(): EntryPersistenceDecision
}

/** Synchronous commit orchestration. Host serializes capability calls and publication; state
 * callbacks do not provide a lock. A stale post-write result is rejected, never rolled back.
 * Native failure classification is explicit; no exception can authorize live publication.
 */
class EntryCommitExecutor {
    fun execute(admission: EntryCommitAdmission, port: EntryCommitPort): EntryPersistenceDecision {
        try {
            val before = port.state()
            if (!admission.current(before.generation, before.revision, before.permitted))
                return EntryPersistenceDecision.STALE
            val result = port.persist()
            if (result != EntryPersistenceDecision.SAVED) return result
            val after = port.state()
            return if (admission.complete(after.generation, after.revision, after.permitted))
                EntryPersistenceDecision.SAVED else EntryPersistenceDecision.STALE
        } catch (_: Exception) { return EntryPersistenceDecision.FAILED }
        finally { admission.cancel() }
    }
    override fun toString() = "EntryCommitExecutor(redacted)"
}
