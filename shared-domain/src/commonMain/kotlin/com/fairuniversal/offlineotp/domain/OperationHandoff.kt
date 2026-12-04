package com.fairuniversal.offlineotp.domain

/** Two-method lock a host supplies; common code never assumes a platform lock or thread type. */
interface OperationLock {
    fun lock()
    fun unlock()
}

/**
 * Secret and result handoff for one host operation that crosses a worker boundary: hardware unlock,
 * enrollment, seed copy, OATH read/mutation and key removal.
 *
 * Every host used to carry its own `Attempt`/`Work` class with the same four rules, and each copy had
 * to get all of them right:
 *
 * 1. the worker takes the input **once** — a PIN, a vault key or a detached entry;
 * 2. the worker offers its result **once**, and a refused offer releases the value here, so a late
 *    worker cannot leave a decrypted vault or a released entry alive behind a closed screen;
 * 3. a cancellation wipes what the host still holds and releases a result nobody may adopt, so a
 *    canceled touch prompt cannot leave a key or a code alive behind a closed screen;
 * 4. the result is taken **once**, so a duplicated callback cannot deliver twice.
 *
 * This is deliberately *not* an authority: whether a result may be adopted at all stays with
 * `SessionAuthority`/`UnlockAttemptPolicy`, and whether a screen still exists stays with the host's
 * own admission predicate. This object only owns the handoff itself, so a host bug there cannot leak
 * a secret or resurrect a result.
 */
class OperationHandoff<I : Any, R : Any>(
    input: I,
    private val lock: OperationLock,
    private val wipe: (I) -> Unit,
    private val discard: (R) -> Unit = {}
) {
    private var held: I? = input
    private var result: R? = null
    private var offered = false
    private var canceled = false

    private inline fun <T> locked(action: () -> T): T {
        lock.lock()
        return try { action() } finally { lock.unlock() }
    }

    /** The input, exactly once. Null after the worker took it, or after a cancellation wiped it. */
    fun take(): I? = locked {
        val value = held
        held = null
        value
    }

    /**
     * The worker's result, at most once. False means the result may not be adopted — the operation
     * was canceled, or the worker tried to offer twice — and it has already been released through
     * `discard`, so the caller only has to stop using it.
     */
    fun offer(value: R): Boolean {
        val accepted = locked {
            if (canceled || offered) false else {
                offered = true
                result = value
                true
            }
        }
        // Never run host cleanup under the lock: a discard may close a vault or a window.
        if (!accepted) discard(value)
        return accepted
    }

    /** The result if one was offered and not canceled; cleared, so it can be delivered only once. */
    fun takeResult(): R? = locked {
        val value = result
        result = null
        value
    }

    fun isCanceled(): Boolean = locked { canceled }

    /**
     * Wipe an input the worker never took and release an undelivered result. Idempotent: a second
     * cancellation wipes nothing twice, so a host may cancel from a dialog dismissal and again from
     * `close()` without re-using a released secret.
     */
    fun cancel() {
        lock.lock()
        var input: I? = null
        var dropped: R? = null
        try {
            canceled = true
            input = held
            held = null
            dropped = result
            result = null
        } finally {
            lock.unlock()
        }
        input?.let(wipe)
        dropped?.let(discard)
    }

    override fun toString() = "OperationHandoff(redacted)"
}
