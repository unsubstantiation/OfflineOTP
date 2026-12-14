package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Utilities.PreferencesExport
import com.fairuniversal.offlineotp.desktop.storage.ExclusiveExportFile
import java.io.File
import java.util.concurrent.Executor

/**
 * Desktop preferences export — the same plaintext-export lifecycle every other desktop exporter
 * uses (exclusive write session on a worker, payload wiped by the spine, currency re-checked
 * before the bytes are handed over, the outcome mapped onto [PlaintextExportStatus]). It differs
 * only in having no selection or confirmation step: one settings file goes straight to the write.
 *
 * [PreferencesExport.Export.zero] is exactly the spine's `ByteArray.fill(0)` wipe, so the payload
 * travels as bytes. `keysWritten` (a count, not secret) is captured before the hand-off; the
 * non-secret `skipped` key names never reach the spine to begin with.
 */
class DesktopPreferencesExport(state: DesktopVaultState, worker: Executor,
    dispatch: (Runnable) -> Unit, private val snapshot: () -> PreferencesExport.Export,
    changed: () -> Unit, write: (File, ByteArray) -> Unit = ExclusiveExportFile::writeNew)
    : PlaintextExportControl<DesktopPreferencesExport.PreferencesExportRequest>(state, worker, dispatch, changed, write) {

    /** Request marker for the preferences write; the control tracks the byte count beside it. */
    class PreferencesExportRequest : PlaintextExportMutableRequest(PlaintextExportStatus.CONFIRM)

    var count = 0
        private set

    /** Null between exports — after close, dismiss or a declined hand-off; non-null while a write is live. */
    val status: PlaintextExportStatus? get() = pending?.status

    fun dismiss() { pending?.let(::dismiss); count = 0; changed() }

    fun submit(file: File, active: () -> Boolean): Boolean {
        if (!canOpen() || !active()) return false
        val request = PreferencesExportRequest()
        openPending(request)
        val bytes = preparePayload(request, active) {
            val data = snapshot()
            count = data.keysWritten
            data.bytes
        } ?: run {
            if (request.status != PlaintextExportStatus.FAILED) dismiss(request)
            return false
        }
        val written = beginWrite(request, bytes, file, active)
        if (!written) { dismiss(request); count = 0 } // The hand-off lost currency; the spine wiped the bytes, leave no FAILED dialog.
        return written
    }
}
