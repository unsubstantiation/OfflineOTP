package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.JvmOperationLock
import com.fairuniversal.offlineotp.domain.OperationHandoff
import com.fairuniversal.offlineotp.ui.portable.FileImportPreviewFlow
import com.fairuniversal.offlineotp.ui.portable.RestorePreviewAuthority
import java.io.File
import java.util.concurrent.Executor

/** Detached worker decoding; explicit UI-thread confirmation transfers ownership to EntryEditor. */
open class DesktopFileImport<Input : Any>(
    private val state: DesktopVaultState,
    private val worker: Executor,
    private val dispatch: (Runnable) -> Unit,
    private val changed: () -> Unit,
    /** Must consume all imported entries on both success and failure. */
    private val install: (List<Entry>) -> Int?,
    private val decode: (File, Input) -> ArrayList<Entry>
) {
    class Request internal constructor(internal val source: File, internal val generation: Long,
                                       internal val authorityKey: javax.crypto.SecretKey) {
        internal val flow = FileImportPreviewFlow(generation)
        val busy: Boolean get() = flow.busy
        val failed: Boolean get() = flow.failed
        internal var entries: ArrayList<Entry>? = null
        val count: Int? get() = flow.count
        val choiceLabels: List<String> get() = entries?.map { com.fairuniversal.offlineotp.ui.portable.SshBossCandidatePresentation.label(if (it.isSshKey()) "SSH_KEY" else "PASSWORD", it.getIssuer(), it.getLabel()) } ?: emptyList()
    }
    /** One decode: the shared handoff owns its one-shot input and the entries it offered. */
    private class Work<Input : Any>(input: Input) {
        val handoff = OperationHandoff<Input, ArrayList<Entry>>(
            input, JvmOperationLock(), wipe = {},
            discard = { entries -> entries.forEach { it.destroy() }; entries.clear() })
        fun takeInput(): Input? = handoff.take()
        fun offer(entries: ArrayList<Entry>): Boolean = handoff.offer(entries)
        fun take(): ArrayList<Entry>? = handoff.takeResult()
        fun cancel() { handoff.cancel() }
    }
    var pending: Request? = null
        private set
    var importedCount: Int? = null
        private set
    private var resultIdentity: Any = Any()
    val noticeIdentity: Any? get() = if (importedCount == null) null else resultIdentity
    private var closed = false
    private var work: Work<Input>? = null

    fun open(source: File) {
        if (closed || state.isLocked || pending != null) return
        importedCount = null; pending = Request(source, state.generation, state.key); changed()
    }
    fun dismiss(request: Request) {
        if (pending !== request) return
        work?.cancel(); work = null
        request.flow.close()
        request.entries?.let(::destroy); request.entries = null
        pending = null; changed()
    }
    /** Reject acknowledgements captured by an older result, even if its count was identical. */
    fun dismissNotice(expectedIdentity: Any? = noticeIdentity): Boolean {
        if (closed || state.isLocked || expectedIdentity == null || expectedIdentity !== noticeIdentity) return false
        importedCount = null; changed(); return true
    }
    fun close() {
        closed = true; work?.cancel(); work = null
        pending?.flow?.close()
        pending?.entries?.let(::destroy); pending?.entries = null
        pending = null; importedCount = null
    }
    fun submit(request: Request, input: Input, active: () -> Boolean): Boolean {
        val authority = authority(request, active)
        val ticket = request.flow.beginRead(authority)
        if (ticket == 0L) return false
        val task = Work(input)
        work = task; changed()
        try {
            worker.execute {
                if (state.isLocked || state.generation != request.generation) { task.cancel(); return@execute }
                val value = task.takeInput() ?: return@execute
                val entries = try { decode(request.source, value) } catch (_: Exception) { null }
                if (entries != null && !task.offer(entries)) return@execute
                if (state.isLocked || state.generation != request.generation) { task.cancel(); return@execute }
                try { dispatch(Runnable {
                    if (!valid(request) || work !== task) { task.cancel(); return@Runnable }
                    work = null
                    val decoded = task.take()
                    if (request.flow.decoded(ticket, authority, decoded?.size)) request.entries = decoded
                    else decoded?.let(::destroy)
                    if (request.flow.revoked && pending === request) dismiss(request) else changed()
                }) } catch (_: Exception) { task.cancel() }
            }
        } catch (_: Exception) {
            task.cancel()
            if (valid(request) && work === task) {
                work = null
                request.flow.decoded(ticket, authority, null)
                changed()
            }
        }
        return true
    }
    /** Confirmation merges into the current vault, deduplicating through EntryEditor. */
    fun confirm(request: Request, active: () -> Boolean): Boolean = confirmUsing(request, active, install)

    fun confirmSelected(request: Request, selected: Set<Int>, active: () -> Boolean): Boolean =
        confirmUsing(request, active, install, selected)

    /** Specialized backup hosts may supply a replace transaction; it must consume entries on every outcome. */
    protected fun confirmUsing(request: Request, active: () -> Boolean, commit: (List<Entry>) -> Int?): Boolean =
        confirmUsing(request, active, commit, null)

    private fun confirmUsing(request: Request, active: () -> Boolean, commit: (List<Entry>) -> Int?, selected: Set<Int>?): Boolean {
        if (!valid(request)) return false
        val entries = request.entries ?: return false
        val authority = authority(request, active)
        val indices = request.flow.beginInstall(authority, selected) ?: return false
        request.entries = null
        val chosen = if (selected == null) entries else {
            val retained = indices.toSet()
            ArrayList<Entry>().also { chosen ->
                entries.forEachIndexed { index, entry -> if (index in retained) chosen.add(entry) else entry.destroy() }
                entries.clear()
            }
        }
        val count = try { commit(chosen) } catch (_: Exception) { null }
        // A committed disk write cannot be undone, but stale UI must not announce success.
        if (!request.flow.complete(authority, count != null)) {
            if (pending === request) dismiss(request)
            return false
        }
        if (count != null) {
            importedCount = count; resultIdentity = Any()
            pending = null
        }
        changed()
        return count != null
    }

    private fun authority(request: Request, active: () -> Boolean) = object : RestorePreviewAuthority {
        override fun generation() = state.generation
        override fun authorized() = valid(request) && active() && valid(request)
    }
    private fun valid(request: Request) = !closed && !state.isLocked && pending === request &&
        state.generation == request.generation && state.key === request.authorityKey

    companion object {
        private fun destroy(entries: ArrayList<Entry>) { entries.forEach { it.destroy() }; entries.clear() }
    }
}
