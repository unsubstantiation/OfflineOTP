package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.JvmOperationLock
import com.fairuniversal.offlineotp.domain.OperationHandoff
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
    class Request internal constructor(internal val source: File) {
        var busy = false
            internal set
        var failed = false
            internal set
        internal var entries: ArrayList<Entry>? = null
        val count: Int? get() = entries?.size
        val choiceLabels: List<String> get() = entries?.map { "[${if (it.isSshKey()) "Key" else "Session"}] ${it.getLabel()}" } ?: emptyList()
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
        importedCount = null; pending = Request(source); changed()
    }
    fun dismiss(request: Request) {
        if (pending !== request) return
        work?.cancel(); work = null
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
        pending?.entries?.let(::destroy); pending?.entries = null
        pending = null; importedCount = null
    }
    fun submit(request: Request, input: Input, active: () -> Boolean): Boolean {
        if (!ready(request) || !active() || !ready(request)) return false
        val task = Work(input)
        work = task; request.busy = true; request.failed = false; changed()
        try {
            worker.execute {
                if (state.isLocked) { task.cancel(); return@execute }
                val value = task.takeInput() ?: return@execute
                val entries = try { decode(request.source, value) } catch (_: Exception) { null }
                if (entries != null && !task.offer(entries)) return@execute
                if (state.isLocked) { task.cancel(); return@execute }
                try { dispatch(Runnable {
                    if (!valid(request) || work !== task) { task.cancel(); return@Runnable }
                    val live = active()
                    if (!live || !valid(request) || work !== task) {
                        task.cancel()
                        if (pending === request && work === task) dismiss(request)
                        return@Runnable
                    }
                    work = null; request.busy = false
                    request.entries = task.take()
                    request.failed = request.entries == null
                    changed()
                }) } catch (_: Exception) { task.cancel() }
            }
        } catch (_: Exception) {
            task.cancel()
            if (valid(request) && work === task) {
                work = null; request.busy = false; request.failed = true; changed()
            }
        }
        return true
    }
    /** Confirmation merges into the current vault, deduplicating through EntryEditor. */
    fun confirm(request: Request, active: () -> Boolean): Boolean = confirmUsing(request, active, install)

    fun confirmSelected(request: Request, selected: Set<Int>, active: () -> Boolean): Boolean {
        if (!valid(request) || request.busy || !active() || !valid(request)) return false
        val entries = request.entries ?: return false
        if (selected.isEmpty() || selected.any { it !in entries.indices }) return false
        val chosen = ArrayList<Entry>()
        entries.forEachIndexed { index, entry -> if (index in selected) chosen.add(entry) else entry.destroy() }
        entries.clear(); request.entries = chosen
        return confirm(request, active)
    }

    /** Specialized backup hosts may supply a replace transaction; it must consume entries on every outcome. */
    protected fun confirmUsing(request: Request, active: () -> Boolean, commit: (List<Entry>) -> Int?): Boolean {
        if (!valid(request) || request.busy || !active() || !valid(request)) return false
        val entries = request.entries ?: return false
        request.entries = null
        val count = try { commit(entries) } catch (_: Exception) { null }
        // The installer owns entries on every outcome. Completed disk writes remain committed,
        // but a deadline crossed during persistence must not publish a notice or retry dialog.
        val live = active()
        if (!live || !valid(request)) {
            if (pending === request) dismiss(request)
            return false
        }
        if (count != null) {
            importedCount = count; resultIdentity = Any()
            pending = null
        } else request.failed = true
        changed()
        return count != null
    }

    private fun ready(request: Request) = valid(request) && !request.busy && request.count == null
    private fun valid(request: Request) = !closed && !state.isLocked && pending === request

    companion object {
        private fun destroy(entries: ArrayList<Entry>) { entries.forEach { it.destroy() }; entries.clear() }
    }
}
