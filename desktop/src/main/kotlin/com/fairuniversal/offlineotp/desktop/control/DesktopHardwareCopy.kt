package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.HardwareOathClient
import com.fairuniversal.offlineotp.Utilities.InputPolicy
import com.fairuniversal.offlineotp.Utilities.JvmOperationLock
import com.fairuniversal.offlineotp.domain.OperationHandoff
import com.fairuniversal.offlineotp.ui.vault.HardwareAccountLabel
import java.util.concurrent.Executor

/** Explicit seed-export authority. A worker receives a detached entry, never a live vault entry. */
class DesktopHardwareCopy(private val state: DesktopVaultState, private val worker: Executor,
    private val dispatch: (Runnable) -> Unit, private val changed: () -> Unit,
    private val copy: (CharArray?, Entry, HardwareKeyManager.CancelToken) -> HardwareKeyManager.Result<Unit>) {
    enum class Status { SELECT, CONFIRM, WRITING, COPIED, FAILED, NO_KEY }
    /** Why the picker did or did not open; the host copies the phone's message for the empty case. */
    enum class OpenResult { OPENED, NOTHING_TO_COPY, REFUSED }
    private companion object {
        /** Host copy for a vault entry that carries neither an issuer nor a label. */
        const val UNNAMED = "Unnamed account"
        const val INTERRUPTED =
            "Copy canceled. The account may already be written to the key; read the key before retrying. Vault unchanged."
    }
    class Request internal constructor(internal val entries: List<Entry>) {
        val labels = entries.map {
            HardwareAccountLabel.forCopy(it.getIssuer(), it.getLabel(), it.getType().toString(), UNNAMED)
        }
        var selected = -1
            internal set
        var status = Status.SELECT
            internal set
    }
    /** One copy: the native cancel token plus the shared one-shot entry/PIN handoff. */
    private class Work(entry: Entry, pin: CharArray) {
        val token = HardwareKeyManager.CancelToken()
        val handoff = OperationHandoff<Pair<Entry, CharArray>, HardwareKeyManager.Result<Unit>>(
            entry to pin, JvmOperationLock(),
            wipe = { (source, password) -> source.destroy(); password.fill(' ') })
        fun cancel() { token.cancel(); handoff.cancel() }
    }
    var pending: Request? = null
        private set
    private var work: Work? = null
    private var closed = false
    private fun current(request: Request) = !closed && !state.isLocked && pending === request
    /**
     * Opens the picker. The phone has always refused to present an empty one (`hardware_no_candidates`
     * says no compatible TOTP or HOTP account exists); this form opened a dialog with nothing in it,
     * which offers the user no way forward and no reason. [OpenResult.NOTHING_TO_COPY] lets the host
     * say the same sentence instead.
     */
    fun open(): OpenResult {
        if (closed || state.isLocked || pending != null) return OpenResult.REFUSED
        val candidates = state.entries().filter { HardwareOathClient.canCopy(it) }
        if (candidates.isEmpty()) return OpenResult.NOTHING_TO_COPY
        pending = Request(candidates); changed()
        return OpenResult.OPENED
    }
    fun select(request: Request, index: Int, active: () -> Boolean): Boolean {
        if (!current(request) || request.status != Status.SELECT || !active() || !current(request)) return false
        val entry = request.entries.getOrNull(index) ?: return false
        if (!state.containsEntry(entry)) return false
        request.selected = index; request.status = Status.CONFIRM; changed(); return true
    }
    /**
     * Cancels the pending copy and closes the form. Returns the warning when a write was already in
     * flight: cancelling cannot undo a credential the key may already have received, and the Android
     * copy flow has always reported that (`hardware_copy_uncertain`). Null when nothing was writing.
     */
    fun dismiss(request: Request): String? {
        if (pending !== request) return null
        val writing = work != null
        work?.cancel(); work = null; pending = null; changed()
        return if (writing) INTERRUPTED else null
    }
    fun close() { closed = true; pending?.let(::dismiss) }
    fun submit(request: Request, pin: CharArray, active: () -> Boolean): Boolean {
        if (!current(request) || request.status != Status.CONFIRM || pin.size > InputPolicy.MAX_TEXT_CHARS || !active() || !current(request)) {
            pin.fill(' '); return false
        }
        val source = request.entries.getOrNull(request.selected)
        if (source == null || !state.containsEntry(source) || !HardwareOathClient.canCopy(source)) {
            pin.fill(' '); dismiss(request); return false
        }
        val detached = try { source.detachedCopy() } catch (_: Exception) {
            pin.fill(' '); request.status = Status.FAILED; changed(); return false
        }
        if (!active() || !current(request)) { detached.destroy(); pin.fill(' '); return false }
        val task = Work(detached, pin); work = task; request.status = Status.WRITING; changed()
        try {
            worker.execute {
                val input = task.handoff.take() ?: return@execute
                val result = try {
                    if (task.token.isCanceled() || state.isLocked) HardwareKeyManager.Result.Canceled
                    else copy(input.second, input.first, task.token)
                } catch (_: Exception) { HardwareKeyManager.Result.Failed }
                finally { input.first.destroy(); input.second.fill(' ') }
                try { dispatch(Runnable {
                    if (current(request) && work === task && active() && current(request)) {
                        work = null
                        request.status = when (result) {
                            is HardwareKeyManager.Result.Ok -> Status.COPIED
                            HardwareKeyManager.Result.NoKey -> Status.NO_KEY
                            else -> Status.FAILED
                        }
                        changed()
                    }
                }) } catch (_: Exception) { task.cancel() }
            }
        } catch (_: Exception) {
            task.cancel()
            if (current(request) && work === task) { work = null; request.status = Status.FAILED; changed() }
        }
        return true
    }
}
