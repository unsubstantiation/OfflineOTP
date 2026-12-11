package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.desktop.storage.ExclusiveExportFile
import com.fairuniversal.offlineotp.domain.AccountName
import java.io.File
import java.util.concurrent.Executor

/** Plaintext export requires a current, identity-bound confirmation. UI-thread owner. */
class DesktopEmailExport(state: DesktopVaultState, worker: Executor,
    dispatch: (Runnable) -> Unit, changed: () -> Unit,
    write: (File, ByteArray) -> Unit = ExclusiveExportFile::writeNew)
    : MultiSelectExportControl(state, worker, dispatch, changed, write) {
    fun open(file: File) {
        if (!canOpen()) return
        openPending(SelectiveExportRequest(file, initialStatus = PlaintextExportStatus.CONFIRM))
    }
    fun openSelective(active: () -> Boolean): Boolean {
        if (!active()) return false
        val candidates = state.entries()
            .filter { it.isEmail() }
            .map { entry ->
                ExportCandidate(entry.getListId(), AccountName.of(entry.getIssuer(), entry.getLabel(), "Email account"))
            }
        return openSelection(candidates)
    }
    fun confirm(request: SelectiveExportRequest, active: () -> Boolean): Boolean {
        if (!current(request) || request.status != PlaintextExportStatus.CONFIRM || !active()) return false
        val target = request.file ?: return false
        // Never borrow live entries on a worker. Snapshot only after explicit plaintext consent.
        val chosenIds = request.selectedIds
        val entries = state.entries().filter {
            it.isEmail() && (chosenIds == null || it.getListId() in chosenIds)
        }
        val bytes = try { EmailAccounts.exportBackup(entries) } catch (_: Exception) {
            return preparationFailed(request)
        }
        request.count = entries.size
        return beginWrite(request, bytes, target, active)
    }
}
