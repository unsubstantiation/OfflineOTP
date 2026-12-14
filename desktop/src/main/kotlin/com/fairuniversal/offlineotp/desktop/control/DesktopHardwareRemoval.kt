package com.fairuniversal.offlineotp.desktop.control

import java.util.concurrent.Executor
import com.fairuniversal.offlineotp.ui.portable.HardwareRemovalFlow

/** Confirmation-bound local enrollment removal; never contacts or resets a physical key. */
class DesktopHardwareRemoval(private val state: DesktopVaultState, private val worker: Executor,
    private val dispatch: (Runnable) -> Unit, private val remove: () -> Unit, private val changed: () -> Unit) {
    enum class Status { CONFIRM, REMOVING, REMOVED, FAILED }
    class Request internal constructor(internal val generation: Long) {
        internal val flow = HardwareRemovalFlow(generation)
        val status: Status get() = Status.valueOf(flow.phase.name)
        @Volatile internal var canceled = false
    }
    var pending: Request? = null
        private set
    private var closed = false
    private fun current(request: Request) = !closed && !state.isLocked && pending === request
    fun open() { if (!closed && !state.isLocked && pending == null) { pending = Request(state.generation); changed() } }
    fun dismiss(request: Request) {
        if (pending !== request) return
        request.canceled = true; request.flow.close(); pending = null; changed()
    }
    fun close() { closed = true; pending?.let(::dismiss) }
    fun confirm(request: Request, active: () -> Boolean): Boolean {
        if (!current(request) || !request.flow.begin({ state.generation }, { active() && current(request) })) return false
        changed()
        try {
            worker.execute {
                if (request.canceled || state.isLocked || state.generation != request.generation) return@execute
                // Once deletion starts it may complete despite cancellation. Never restore an old record.
                val result = try { remove(); true } catch (_: Exception) { false }
                try { dispatch(Runnable {
                    if (request.flow.complete(result, state.generation, current(request) && active() && current(request))) changed()
                }) } catch (_: Exception) { request.canceled = true }
            }
        } catch (_: Exception) { if (request.flow.complete(false, state.generation, current(request))) changed() }
        return true
    }
}
