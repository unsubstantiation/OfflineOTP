package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Utilities.BoundedInputReader
import com.fairuniversal.offlineotp.Utilities.PreferencesExport
import com.fairuniversal.offlineotp.desktop.storage.DesktopPreferencesImportPlan
import com.fairuniversal.offlineotp.ui.portable.PreferencesImportAdmission
import com.fairuniversal.offlineotp.ui.portable.PreferencesImportAuthority
import com.fairuniversal.offlineotp.ui.portable.PreferencesImportSummary
import com.fairuniversal.offlineotp.ui.portable.PreferencesImportFailure
import java.io.File
import java.util.concurrent.Executor

/** Worker preparation followed by an identity/lifetime-checked UI-thread settings transaction. */
class DesktopPreferencesImport(private val state: DesktopVaultState, private val worker: Executor,
    private val dispatch: (Runnable) -> Unit, private val changed: () -> Unit,
    private val apply: (DesktopPreferencesImportPlan) -> Boolean,
    private val read: (File) -> DesktopPreferencesImportPlan = ::readPlan) {
    class Request internal constructor(internal val generation: Long) {
        internal val flow = PreferencesImportAdmission(generation)
        val busy: Boolean get() = flow.busy
        val failed: Boolean get() = flow.failure != null
        var plan: DesktopPreferencesImportPlan? = null
            internal set
    }
    var pending: Request? = null
        private set
    var appliedCount: Int? = null
        private set
    private var resultIdentity: Any = Any()
    val noticeIdentity: Any? get() = if (appliedCount == null) null else resultIdentity
    private var closed = false
    private class Work { @Volatile var cancelled = false }
    private var work: Work? = null
    fun dismiss(request: Request) {
        if (pending !== request) return
        work?.cancelled = true; work = null; request.flow.close(); request.plan = null; pending = null; changed()
    }
    /** Reject acknowledgements captured by an older result, even if its count was identical. */
    fun dismissNotice(expectedIdentity: Any? = noticeIdentity): Boolean {
        if (closed || state.isLocked || expectedIdentity == null || expectedIdentity !== noticeIdentity) return false
        appliedCount = null; changed(); return true
    }
    fun close() { closed = true; pending?.let(::dismiss); appliedCount = null }
    fun open(source: File, active: () -> Boolean): Boolean {
        if (closed || state.isLocked || pending != null) return false
        val request = Request(state.generation)
        pending = request
        val authority = authority(request, active)
        val ticket = request.flow.beginRead(authority)
        if (ticket == 0L) { if (pending === request) pending = null; return false }
        val task = Work()
        work = task; appliedCount = null; changed()
        try {
            worker.execute {
                if (task.cancelled || state.isLocked || state.generation != request.generation) return@execute
                val plan = try { read(source) } catch (_: Exception) { null }
                if (task.cancelled || state.isLocked || state.generation != request.generation) return@execute
                try { dispatch(Runnable {
                    if (valid(request) && work === task) {
                        work = null
                        val summary = plan?.let { PreferencesImportSummary(it.applied, it.unknownCount + it.refusedCount, false) }
                        if (request.flow.decoded(ticket, authority, summary, PreferencesImportFailure.INVALID)) request.plan = plan
                        if (valid(request)) changed()
                    }
                }) } catch (_: Exception) { task.cancelled = true }
            }
        } catch (_: Exception) {
            task.cancelled = true
            if (work === task) {
                work = null
                request.flow.decoded(ticket, authority, null, PreferencesImportFailure.INVALID)
                if (valid(request)) changed()
            }
        }
        return true
    }
    fun confirm(request: Request, active: () -> Boolean, refresh: (DesktopPreferencesImportPlan) -> Unit): Boolean {
        if (!valid(request)) return false
        val plan = request.plan ?: return false
        val authority = authority(request, active)
        if (!request.flow.beginApply(authority)) return false
        val saved = try { apply(plan) } catch (_: Exception) { false }
        // Do not let imported timeout settings extend an already expired session.
        if (!request.flow.complete(authority, saved, PreferencesImportFailure.INVALID)) return false
        if (!saved) { if (valid(request)) changed(); return false }
        pending = null; request.plan = null; appliedCount = plan.applied; resultIdentity = Any()
        refresh(plan); changed(); return true
    }
    private fun authority(request: Request, active: () -> Boolean) = object : PreferencesImportAuthority {
        override fun generation() = state.generation
        override fun authorized() = valid(request) && active() && valid(request)
    }
    private fun valid(request: Request) = !closed && !state.isLocked && pending === request && state.generation == request.generation
    companion object {
        private fun readPlan(file: File): DesktopPreferencesImportPlan {
            val bytes = file.inputStream().use { BoundedInputReader.read(it, PreferencesExport.MAX_BYTES) }
            return try { DesktopPreferencesImportPlan.prepare(bytes) } finally { bytes.fill(0) }
        }
    }
}
