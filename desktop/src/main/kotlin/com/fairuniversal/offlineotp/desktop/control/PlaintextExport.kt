package com.fairuniversal.offlineotp.desktop.control

import java.io.File
import java.util.concurrent.Executor

/**
 * Plaintext-export lifecycle shared by the archive, password, email, Thunderbird and preferences
 * exporters. `SELECT`/`CONFIRM` only occur on the exportable single/multi-select pickers; the
 * direct preferences export starts at `WRITING`. One enum keeps the Compose host's dialog
 * `when` branches exhaustive over a single type instead of five private copies.
 */
typealias PlaintextExportStatus = com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase

/** One candidate in a multi-select plaintext export (the email and Thunderbird pickers). */
data class ExportCandidate(val entryId: Long, val label: String)

/** Marker for a plaintext-export request: every exporter reports the same lifecycle. Reads only; the owning control assigns. */
interface PlaintextExportRequest {
    val status: PlaintextExportStatus
}

/**
 * Write seam shared by the request markers: the export spine assigns, everyone else reads.
 * Public because the request classes are public; the setter stays module-internal.
 */
abstract class PlaintextExportMutableRequest(initialStatus: PlaintextExportStatus) : PlaintextExportRequest {
    internal val flow = com.fairuniversal.offlineotp.ui.portable.PlaintextExportFlow(initialStatus)
    final override val status: PlaintextExportStatus get() = flow.phase
}

/**
 * Multi-select request shared by the email and Thunderbird exports. `selectedIds` stays null when
 * the request was opened without a selection step (email's "export everything" path starts
 * directly in CONFIRM with no chosen ids).
 */
class SelectiveExportRequest internal constructor(
    internal var file: File?,
    val candidates: List<ExportCandidate> = emptyList(),
    initialStatus: PlaintextExportStatus = PlaintextExportStatus.CONFIRM
) : PlaintextExportMutableRequest(initialStatus) {
    var selectedIds: Set<Long>? = null
        internal set
    var count: Int = 0
        internal set
}

/** Single-select request shared by the archive and password-group exports. */
abstract class SingleSelectExportRequest : PlaintextExportMutableRequest(PlaintextExportStatus.SELECT) {
    var selected: Int = -1
        internal set
    var file: File? = null
        internal set
}

/**
 * Write spine and pending-request lifecycle shared by the archive, password, email, Thunderbird and
 * preferences exporters. The selection/confirm flow differs per exporter; everything else — the exclusive
 * write session, the `pending` snapshot, close-on-lock, the currency re-check before handing bytes
 * to the worker and the outcome→status mapping — lives here exactly once. The payload is wiped by
 * [ExportWriteSession] on the worker, never on the UI thread.
 */
abstract class PlaintextExportControl<R : PlaintextExportMutableRequest>(
    protected val state: DesktopVaultState,
    worker: Executor,
    dispatch: (Runnable) -> Unit,
    protected val changed: () -> Unit,
    write: (File, ByteArray) -> Unit
) {
    private val session = ExportWriteSession<ByteArray>(
        state, worker, dispatch,
        wipe = { it.fill(0) },
        perform = { data, target -> write(target, data) })

    var pending: R? = null
        private set
    private var closed = false

    /** True while [request] is the one pending export, the vault is unlocked and this control is open. */
    protected fun current(request: R): Boolean = request.flow.current(state.generation, !closed && !state.isLocked && pending === request)

    /** True when no export is pending, the control is open and the vault is unlocked. */
    protected fun canOpen(): Boolean = !closed && !state.isLocked && pending == null

    /** Publish [request] as the one pending export. Subclasses build, they do not assign. */
    protected fun openPending(request: R) {
        check(request.flow.bind(state.generation))
        pending = request
        changed()
    }

    open fun dismiss(request: R) {
        if (pending !== request) return
        request.flow.close()
        session.cancel()
        pending = null
        changed()
    }

    fun close() {
        closed = true
        pending?.let(::dismiss)
    }

    /** Native serializers provide bytes; common state owns preparation admission and failure. */
    protected fun preparePayload(request: R, active: () -> Boolean, create: () -> ByteArray): ByteArray? {
        val before = request.status
        val bytes = request.flow.prepare({ state.generation }, { current(request) && active() && current(request) }, create)
        if (request.status != before && current(request)) changed()
        return bytes
    }

    /**
     * Hand authorized bytes to the [ExportWriteSession] spine. Re-verifies currency first (an
     * unlock/close between serializing and here must not write), marks the request WRITING and
     * completes with the outcome mapped onto [PlaintextExportStatus] on the UI thread. The spine
     * wipes [bytes] exactly once.
     */
    protected fun beginWrite(request: R, bytes: ByteArray, target: File, active: () -> Boolean): Boolean {
        if (!request.flow.beginWrite(state.generation, current(request) && active() && current(request))) {
            bytes.fill(0); return false
        }
        changed()
        // A native change callback may dismiss/lock/rekey before the worker handoff exists.
        if (!current(request) || request.status != PlaintextExportStatus.WRITING || !active() || !current(request)) {
            bytes.fill(0); return false
        }
        session.start(bytes, target, current = { current(request) && active() }) { outcome ->
            if (request.flow.complete(outcome, state.generation, current(request) && active() && current(request))) changed()
        }
        return true
    }
}

/**
 * Multi-select picker shared by the email and Thunderbird exporters: the SELECT → CONFIRM
 * chooser is byte-for-byte the same flow, only the candidate source and the serialized payload
 * differ.
 */
abstract class MultiSelectExportControl(
    state: DesktopVaultState,
    worker: Executor,
    dispatch: (Runnable) -> Unit,
    changed: () -> Unit,
    write: (File, ByteArray) -> Unit
) : PlaintextExportControl<SelectiveExportRequest>(state, worker, dispatch, changed, write) {

    /** Open the SELECT step over [candidates]; false when locked, closed, busy or nothing to offer. */
    protected fun openSelection(candidates: List<ExportCandidate>): Boolean {
        if (!canOpen() || candidates.isEmpty()) return false
        openPending(SelectiveExportRequest(
            file = null, candidates = candidates, initialStatus = PlaintextExportStatus.SELECT))
        return true
    }

    /** Shared SELECT → CONFIRM selection bound to the chosen destination [target]. */
    fun choose(request: SelectiveExportRequest, selectedIndices: Set<Int>, target: File, active: () -> Boolean): Boolean {
        if (!current(request) || request.status != PlaintextExportStatus.SELECT ||
            !active() || !current(request)) return false
        if (!request.flow.choose(selectedIndices, request.candidates.size, state.generation, current(request))) return false
        request.selectedIds = request.flow.selectedIndices.map { request.candidates[it].entryId }.toSet()
        request.file = target
        request.count = request.selectedIds!!.size
        changed()
        return true
    }
}

/**
 * Single-select picker shared by the archive and password-group exports: one stored item chosen
 * by index, then the same confirmation step.
 */
abstract class SingleSelectExportControl<R : SingleSelectExportRequest>(
    state: DesktopVaultState,
    worker: Executor,
    dispatch: (Runnable) -> Unit,
    changed: () -> Unit,
    write: (File, ByteArray) -> Unit
) : PlaintextExportControl<R>(state, worker, dispatch, changed, write) {

    /** How many items this request can offer, for the index bounds check. */
    protected abstract fun candidateCount(request: R): Int

    /** Shared SELECT → CONFIRM single-item choice bound to the chosen destination [file]. */
    fun choose(request: R, index: Int, file: File, active: () -> Boolean): Boolean {
        if (!current(request) || request.status != PlaintextExportStatus.SELECT ||
            index !in 0 until candidateCount(request) || !active() || !current(request)) return false
        if (!request.flow.choose(setOf(index), candidateCount(request), state.generation, current(request))) return false
        request.selected = request.flow.selectedIndices.single()
        request.file = file
        changed()
        return true
    }
}
