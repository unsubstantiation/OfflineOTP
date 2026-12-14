package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.desktop.storage.ExclusiveExportFile
import java.io.File
import java.util.concurrent.Executor

/** UI-thread authority over one detached plan and one explicitly confirmed CSV write. */
class DesktopPasswordExport(state: DesktopVaultState, worker: Executor,
    dispatch: (Runnable) -> Unit, changed: () -> Unit,
    write: (File, ByteArray) -> Unit = ExclusiveExportFile::writeNew)
    : SingleSelectExportControl<DesktopPasswordExport.Request>(state, worker, dispatch, changed, write) {
    class Request internal constructor(internal val plan: DesktopPasswordExportPlan) : SingleSelectExportRequest() {
        val groups get() = plan.groups
        val foreignPasswords get() = plan.foreignPasswords
        val archives get() = plan.archives
    }
    protected override fun candidateCount(request: Request) = request.groups.size
    fun open(active: () -> Boolean): Boolean {
        if (!canOpen() || !active()) return false
        val plan = try { DesktopPasswordExportPlan.prepare(state) } catch (_: Exception) { return false }
        if (!canOpen() || !active()) { plan.close(); return false }
        openPending(Request(plan))
        return true
    }
    override fun dismiss(request: Request) {
        if (pending !== request) return
        request.plan.close()
        super.dismiss(request)
    }
    fun confirm(request: Request, active: () -> Boolean): Boolean {
        if (!current(request) || request.status != PlaintextExportStatus.CONFIRM || !active()) return false
        val file = request.file ?: return false
        val bytes = preparePayload(request, active) {
            try { checkNotNull(request.groups.getOrNull(request.selected)?.takeBytes()) }
            finally { request.plan.close() } // Drop unselected secrets immediately after authorization.
        } ?: return false
        return beginWrite(request, bytes, file, active)
    }
}
