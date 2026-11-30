package com.fairuniversal.offlineotp.domain

/** One detached snapshot delivery. The platform must serialize ALL calls with the same lock,
 * including cancellation and mutation-time active checks. This class owns no credentials or
 * resources: the adapter drops its pending input under that lock when take/cancel consumes it.
 * An already executing provider mutation cannot be undone by cancellation.
 */
class AutomaticBackupHandoff {
    private enum class State { QUEUED, RUNNING, DELIVERED, CANCELLED }
    private var state = State.QUEUED

    /** Transfer exactly once; cancellation is terminal even before the worker starts. */
    fun take(): Boolean {
        if (state != State.QUEUED) return false
        state = State.RUNNING
        return true
    }

    /** Authority for encryption, provider mutation and retention checks, not queued work. */
    fun active(): Boolean = state == State.RUNNING

    /** Consume completion authority once, after returning to the presentation executor. */
    fun finish(): Boolean {
        if (state != State.RUNNING) return false
        state = State.DELIVERED
        return true
    }

    fun cancel() { state = State.CANCELLED }
    override fun toString() = "AutomaticBackupHandoff(redacted)"
}
