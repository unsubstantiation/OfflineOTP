package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Utilities.ThunderbirdImport
import com.fairuniversal.offlineotp.desktop.storage.ExclusiveExportFile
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
                ExportCandidate(entry.getListId(),
                    com.fairuniversal.offlineotp.ui.portable.CredentialExportChecklist.label(
                        "thunderbirdExportSelect", entry.getIssuer(), entry.getLabel()))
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
        val bytes = preparePayload(request, active) {
            require(selected.isNotEmpty())
            ThunderbirdImport.exportCsv(selected)
        } ?: return false
        request.count = selected.size
        return beginWrite(request, bytes, target, active)
    }
}
