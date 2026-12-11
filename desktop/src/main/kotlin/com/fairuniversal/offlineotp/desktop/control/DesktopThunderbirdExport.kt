package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Utilities.ThunderbirdImport
import com.fairuniversal.offlineotp.desktop.storage.ExclusiveExportFile
import com.fairuniversal.offlineotp.domain.AccountName
import java.io.File
import java.util.concurrent.Executor

/**
 * Selective Thunderbird CSV exporter for the desktop client, mirroring Android and iOS.
 *
 * First presents all exportable `EMAIL` and `PASSWORD` entries so the user chooses which accounts
 * to include, then requires explicit plaintext confirmation bound to the chosen destination file,
 * writes with `CREATE_NEW`, and scrubs the serialized CSV bytes in `finally`.
 */
class DesktopThunderbirdExport(
    state: DesktopVaultState,
    worker: Executor,
    dispatch: (Runnable) -> Unit,
    changed: () -> Unit,
    write: (File, ByteArray) -> Unit = ExclusiveExportFile::writeNew
) : MultiSelectExportControl(state, worker, dispatch, changed, write) {

    /** Opens selection over exportable live `EMAIL` and `PASSWORD` entries; returns false when none exist. */
    fun open(active: () -> Boolean): Boolean {
        if (!active()) return false
        val candidates = state.entries()
            .filter { ThunderbirdImport.isExportable(it) }
            .map { entry ->
                val kindTag = if (entry.isEmail()) "Email" else "Password"
                ExportCandidate(entry.getListId(),
                    "[$kindTag] " + AccountName.of(entry.getIssuer(), entry.getLabel(), kindTag))
            }
        return openSelection(candidates)
    }

    fun confirm(request: SelectiveExportRequest, active: () -> Boolean): Boolean {
        if (!current(request) || request.status != PlaintextExportStatus.CONFIRM || !active()) return false
        val target = request.file ?: return false
        val selectedIds = request.selectedIds ?: return false
        val selected = state.entries().filter {
            ThunderbirdImport.isExportable(it) && it.getListId() in selectedIds
        }
        if (selected.isEmpty()) {
            return preparationFailed(request)
        }
        val bytes = try {
            ThunderbirdImport.exportCsv(selected)
        } catch (_: Exception) {
            return preparationFailed(request)
        }
        request.count = selected.size
        return beginWrite(request, bytes, target, active)
    }
}
