package com.fairuniversal.offlineotp.ui.portable

/** A plaintext payload and the session generation that produced it. Never authorization. */
class StagedPlaintext internal constructor(
    val bytes: ByteArray,
    val generation: Long
) {
    override fun toString(): String = "StagedPlaintext(redacted)"
}

/**
 * One plaintext payload staged for a file destination, and the rules for keeping it.
 *
 * The phone hand-copied this lifecycle four times: browser CSV, Thunderbird, SSH-BOSS and email
 * exports each carried a `ByteArray?` beside a `Long`, staged one into it, reset both when a picker
 * was cancelled, and wiped on lock. The copies did not actually agree — only the SSH-BOSS one wiped
 * the payload it replaced, so exporting twice in one session left the first payload in memory until
 * a lock. One class now: [stage] wipes what it replaces, [take] hands ownership out exactly once and
 * forgets the generation with it, and [clear] wipes.
 *
 * A staged payload is never authorization. The host still re-checks the session named by
 * [StagedPlaintext.generation] before writing, and still wipes the bytes it receives once the write
 * is done; this class only owns the staging rules that kept drifting apart.
 */
class PendingPlaintextExport {

    private var payload: ByteArray? = null

    /** The session that staged the payload, or -1 when nothing is staged. */
    var generation: Long = -1L
        private set

    val staged: Boolean get() = payload != null

    /** Replaces the staged payload, wiping the one it replaces first. */
    fun stage(bytes: ByteArray, generation: Long) {
        clear()
        payload = bytes
        this.generation = generation
    }

    /** Takes ownership of the staged payload once; a second call yields null. */
    fun take(): StagedPlaintext? {
        val bytes = payload ?: return null
        val stagedGeneration = generation
        payload = null
        generation = -1L
        return StagedPlaintext(bytes, stagedGeneration)
    }

    /** Wipes and forgets the staged payload. Safe when nothing is staged. */
    fun clear() {
        payload?.fill(0)
        payload = null
        generation = -1L
    }

    override fun toString(): String = "PendingPlaintextExport(staged=$staged)"
}
