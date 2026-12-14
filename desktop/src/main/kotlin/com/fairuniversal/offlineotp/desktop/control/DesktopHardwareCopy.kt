package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.HardwareOathClient
import com.fairuniversal.offlineotp.ui.portable.HardwareSeedCopyFlow
import com.fairuniversal.offlineotp.ui.portable.HardwareSeedCopyStage
import com.fairuniversal.offlineotp.ui.portable.HardwareSeedCopyOutcome
import com.fairuniversal.offlineotp.ui.portable.HardwareCommandAuthority
import com.fairuniversal.offlineotp.Utilities.JvmOperationLock
import com.fairuniversal.offlineotp.domain.OperationHandoff
import com.fairuniversal.offlineotp.domain.AccountName
import com.fairuniversal.offlineotp.ui.portable.VaultSentences
import java.util.concurrent.Executor

/** Explicit seed-export authority. A worker receives a detached entry, never a live vault entry. */
class DesktopHardwareCopy(private val state: DesktopVaultState, private val worker: Executor,
    private val dispatch: (Runnable) -> Unit, private val changed: () -> Unit,
    private val copy: (CharArray?, Entry, HardwareKeyManager.CancelToken) -> HardwareKeyManager.Result<Unit>) {
    /** Why the picker did or did not open; the host copies the phone's message for the empty case. */
    enum class OpenResult { OPENED, NOTHING_TO_COPY, REFUSED }
    private companion object {
        /** Host copy for a vault entry that carries neither an issuer nor a label. */
        const val UNNAMED = "Unnamed account"
    }
    class Request internal constructor(internal val entries: List<Entry>, internal val generation: Long) {
        internal val flow = HardwareSeedCopyFlow(generation, entries.size)
        val labels = entries.map {
            AccountName.forCopy(it.getIssuer(), it.getLabel(), it.getType().toString(), UNNAMED)
        }
        val selected: Int get() = flow.selected
        val status: HardwareSeedCopyStage get() = flow.phase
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
    private fun current(request: Request) = !closed && !state.isLocked && pending === request && state.generation == request.generation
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
        pending = Request(candidates, state.generation); changed()
        return OpenResult.OPENED
    }
    fun select(request: Request, index: Int, active: () -> Boolean): Boolean {
        if (!request.flow.select(authority(request, active, index), index)) return false
        changed(); return true
    }

    /**
     * Cancels the pending copy and closes the form. Returns the warning when a write was already in
     * flight: cancelling cannot undo a credential the key may already have received. The Android
     * `hardware_copy_uncertain` face states the same words; both read [VaultSentences.hardware]'s
     * `seedUncertain`. Null when nothing was writing.
     */
    fun dismiss(request: Request): String? {
        if (pending !== request) return null
        val warning = request.flow.close(VaultSentences.hardware)
        work?.cancel(); work = null; pending = null; changed()
        return warning
    }
    fun close() { closed = true; pending?.let(::dismiss) }
    fun submit(request: Request, pin: CharArray, active: () -> Boolean): Boolean {
        val authority = authority(request, active, request.selected)
        if (!request.flow.beginWrite(authority, pin.size, true)) {
            pin.fill(' ')
            val selected = request.entries.getOrNull(request.selected)
            if (current(request) && request.status == HardwareSeedCopyStage.CONFIRM &&
                (selected == null || !state.containsEntry(selected) || !HardwareOathClient.canCopy(selected))) dismiss(request)
            return false
        }
        val source = request.entries.getOrNull(request.selected)
        if (source == null) { pin.fill(' '); dismiss(request); return false }
        val detached = try { source.detachedCopy() } catch (_: Exception) {
            pin.fill(' '); request.flow.complete(authority, HardwareSeedCopyOutcome.UNCERTAIN); changed(); return false
        }
        if (!request.flow.start(authority)) { detached.destroy(); pin.fill(' '); return false }
        val task = Work(detached, pin); work = task; changed()
        try {
            worker.execute {
                val input = task.handoff.take() ?: return@execute
                val result = try {
                    if (task.token.isCanceled() || state.isLocked || state.generation != request.generation) HardwareKeyManager.Result.Canceled
                    else copy(input.second, input.first, task.token)
                } catch (_: Exception) { HardwareKeyManager.Result.Failed }
                finally { input.first.destroy(); input.second.fill(' ') }
                try { dispatch(Runnable {
                    if (current(request) && work === task) {
                        work = null
                        request.flow.complete(authority, when (result) {
                            is HardwareKeyManager.Result.Ok -> HardwareSeedCopyOutcome.COPIED
                            HardwareKeyManager.Result.NoKey -> HardwareSeedCopyOutcome.NO_KEY
                            else -> HardwareSeedCopyOutcome.UNCERTAIN
                        })
                        if (current(request)) changed()
                    }
                }) } catch (_: Exception) { task.cancel() }
            }
        } catch (_: Exception) {
            task.cancel()
            if (current(request) && work === task) { work = null; request.flow.complete(authority, HardwareSeedCopyOutcome.UNCERTAIN); changed() }
        }
        return true
    }
    private fun authority(request: Request, active: () -> Boolean, index: Int) = object : HardwareCommandAuthority {
        override fun generation() = state.generation
        private fun eligible(): Boolean {
            val source = request.entries.getOrNull(index) ?: return false
            return current(request) && state.containsEntry(source) && HardwareOathClient.canCopy(source)
        }
        override fun authorized() = eligible() && active() && eligible()
    }

}
