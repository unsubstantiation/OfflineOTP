package com.fairuniversal.offlineotp.ui.portable

enum class HardwareEnrollmentStage { INPUT, WORKING, ENROLLED, FAILED }

/** One enrollment's presentation admission and completion. Native code snapshots/wipes the key,
 * chooses the transport, optionally locks the session, and persists the resulting envelope.
 * The explicit start boundary binds completion to the post-lock generation, not the old session.
 */
class HardwareEnrollmentFlow(private val generation: Long) {
    var phase: HardwareEnrollmentStage = HardwareEnrollmentStage.INPUT
        private set
    val busy: Boolean get() = !closed && phase == HardwareEnrollmentStage.WORKING
    private var closed = false
    private var checking = false
    private var ticket = 0L
    private var started = false
    private var completing = false
    private var completionGeneration = generation

    fun reserve(port: HardwareCommandAuthority, pinLength: Int): Long {
        if (closed || checking || phase != HardwareEnrollmentStage.INPUT || pinLength !in 0..PortableInputBounds.MAX_TEXT_CHARS) return 0L
        checking = true
        try {
            val valid = try { port.authorized() && port.generation() == generation && !closed } catch (_: Exception) { false }
            if (!valid) return 0L
            ticket = 1L
            phase = HardwareEnrollmentStage.WORKING
            return ticket
        } finally { checking = false }
    }

    /** Native adapter proves the key snapshot/optional lock succeeded before starting transport. */
    fun start(ticket: Long, currentGeneration: Long, permitted: Boolean): Boolean {
        if (closed || checking || this.ticket != ticket || ticket == 0L || !busy || started) return false
        if (!permitted) { fail(ticket); return false }
        completionGeneration = currentGeneration
        started = true
        return true
    }

    /** Reserve completion before any envelope persistence callback can reenter. */
    fun beginCompletion(ticket: Long, port: HardwareCommandAuthority): Boolean {
        if (closed || checking || !started || completing || this.ticket != ticket || !busy) return false
        checking = true
        try {
            val valid = try { port.authorized() && port.generation() == completionGeneration && !closed } catch (_: Exception) { false }
            if (!valid) {
                if (!closed) phase = HardwareEnrollmentStage.FAILED
                return false
            }
            completing = true
            return true
        } finally { checking = false }
    }

    /** Persistence can revoke authority or reenter dismissal. A successful native write is not
     * permission to publish enrollment in a replacement session/window. */
    fun complete(ticket: Long, port: HardwareCommandAuthority, success: Boolean): Boolean {
        if (closed || checking || !completing || this.ticket != ticket || !busy) return false
        checking = true
        try {
            val valid = try { port.authorized() && port.generation() == completionGeneration && !closed }
                catch (_: Exception) { false }
            completing = false
            if (!valid) {
                if (!closed) phase = HardwareEnrollmentStage.FAILED
                return false
            }
            phase = if (success) HardwareEnrollmentStage.ENROLLED else HardwareEnrollmentStage.FAILED
            return true
        } finally { checking = false }
    }

    fun fail(ticket: Long): Boolean {
        if (closed || checking || this.ticket != ticket || ticket == 0L || !busy) return false
        phase = HardwareEnrollmentStage.FAILED
        return true
    }

    fun completionMessage(envelopeReceived: Boolean, nativeError: String?, words: VaultHardwareStrings): String =
        if (phase == HardwareEnrollmentStage.ENROLLED) words.enrollDone
        else if (envelopeReceived) words.enrollRecordUnsaved
        else nativeError ?: words.enrollFailed

    fun close() { closed = true }
}
