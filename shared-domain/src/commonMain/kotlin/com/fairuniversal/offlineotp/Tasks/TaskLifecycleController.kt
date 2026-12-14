package com.fairuniversal.offlineotp.Tasks

enum class TaskFailure { UNEXPECTED_EXCEPTION, NULL_RESULT }
enum class TaskCancellation { EXPLICIT, SESSION_REVOKED }
enum class TaskCompletion { VALUE, FAILURE }
enum class TaskStart { STARTED, ALREADY_SUBMITTED, CANCELED }

/** Value is producer completion, not proof of business success (e.g. wrong-password domain result). */
sealed class TaskOutcome<out T> {
    class Value<T>(val value: T) : TaskOutcome<T>() {
        override fun toString(): String = "TaskOutcome.Value(redacted)"
    }
    class Failure<T>(val error: TaskFailure) : TaskOutcome<T>() {
        override fun toString(): String = "TaskOutcome.Failure($error)"
    }
    class Cancelled<T>(val reason: TaskCancellation) : TaskOutcome<T>() {
        override fun toString(): String = "TaskOutcome.Cancelled($reason)"
    }
}

/** Metadata-only lifecycle. No result payloads/Throwable/Activity references in snapshots. */
sealed class TaskState {
    object Ready : TaskState()
    object Running : TaskState()
    class Completed(val completion: TaskCompletion) : TaskState()
    class Delivered(val completion: TaskCompletion) : TaskState()
    class Cancelled(val reason: TaskCancellation) : TaskState()
}

/** Shared metadata-only lifecycle. Native adapters supply synchronization and own scheduling,
 * results and cleanup; delivery/cancellation/session decisions are not platform-specific. */
class TaskLifecycleController(val generation: Long, private val lock: com.fairuniversal.offlineotp.domain.OperationLock) {
    private var state: TaskState = TaskState.Ready
    private var submitted = false
    private var cancellationDelivered = false
    private inline fun <T> locked(block: () -> T): T {
        lock.lock()
        return try { block() } finally { lock.unlock() }
    }
    fun snapshot(): TaskState = locked { state }
    fun start(): TaskStart = locked {
        if (submitted) return@locked TaskStart.ALREADY_SUBMITTED
        submitted = true
        if (state is TaskState.Cancelled) return@locked TaskStart.CANCELED
        check(state is TaskState.Ready)
        state = TaskState.Running
        TaskStart.STARTED
    }
    fun complete(completion: TaskCompletion): Boolean = locked {
        if (state !is TaskState.Running) return@locked false
        state = TaskState.Completed(completion)
        true
    }
    private fun cancelLocked(reason: TaskCancellation): Boolean {
        if (state is TaskState.Delivered || state is TaskState.Cancelled) return false
        state = TaskState.Cancelled(reason)
        return true
    }
    fun cancel(reason: TaskCancellation): Boolean = locked { cancelLocked(reason) }
    fun observeGeneration(current: Long) = locked {
        if (generation != current) cancelLocked(TaskCancellation.SESSION_REVOKED)
        Unit
    }
    fun deliveryConsumed(): Boolean = locked {
        state is TaskState.Delivered || (state is TaskState.Cancelled && cancellationDelivered)
    }
    fun claimDelivery(): Boolean = locked {
        when (val current = state) {
            is TaskState.Completed -> { state = TaskState.Delivered(current.completion); true }
            is TaskState.Cancelled -> if (cancellationDelivered) false else { cancellationDelivered = true; true }
            else -> false
        }
    }
}
