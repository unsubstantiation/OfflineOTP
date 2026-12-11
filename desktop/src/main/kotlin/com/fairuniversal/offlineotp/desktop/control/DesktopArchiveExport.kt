package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.desktop.storage.ExclusiveExportFile
import java.io.File
import java.util.concurrent.Executor

/** Exact-entry archive selection; copy stored bytes only after explicit plaintext confirmation. */
class DesktopArchiveExport(state: DesktopVaultState, worker: Executor,
    dispatch: (Runnable) -> Unit, changed: () -> Unit,
    write: (File, ByteArray) -> Unit = ExclusiveExportFile::writeNew)
    : SingleSelectExportControl<DesktopArchiveExport.Request>(state, worker, dispatch, changed, write) {
    class Request internal constructor(internal val entries: List<Entry>) : SingleSelectExportRequest() {
        val labels: List<String> = entries.map { it.getLabel() }
    }
    protected override fun candidateCount(request: Request) = request.entries.size
    fun open(active: () -> Boolean): Boolean {
        if (!canOpen() || !active()) return false
        val entries = state.entries().filter { it.isPasswordArchive() }
        if (!canOpen() || !active()) return false
        openPending(Request(entries))
        return true
    }
    fun openForEntry(entryId: Long, file: File, active: () -> Boolean): Boolean {
        if (!canOpen() || !active()) return false
        val entry = state.entries().firstOrNull { it.getListId() == entryId && it.isPasswordArchive() } ?: return false
        if (!canOpen() || !active()) return false
        val request = Request(listOf(entry))
        request.selected = 0
        request.file = file
        request.status = PlaintextExportStatus.CONFIRM
        openPending(request)
        return true
    }
    fun confirm(request: Request, active: () -> Boolean): Boolean {
        if (!current(request) || request.status != PlaintextExportStatus.CONFIRM || !active()) return false
        val file = request.file ?: return false
        val entry = request.entries.getOrNull(request.selected) ?: return false
        if (!state.containsEntry(entry)) { dismiss(request); return false }
        val bytes = try { entry.exportPasswordArchive() } catch (_: Exception) {
            return preparationFailed(request)
        }
        return beginWrite(request, bytes, file, active)
    }
}
