package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase

typealias PlaintextExportKind = com.fairuniversal.offlineotp.ui.portable.PlaintextExportKind

/** Presentation metadata only: never file bytes, paths, credentials, entries or write authority. */
class PlaintextExportNotice(
    val kind: PlaintextExportKind,
    val phase: PlaintextExportPhase,
    val onExport: () -> Unit,
    val onDismiss: () -> Unit,
    val count: Int = 0,
    val selectedPosition: Int = 1,
    val allAccounts: Boolean = false,
    val strings: PlaintextExportNoticeStrings = PlaintextExportNoticeStrings()
) {
    // Selection has its own surface and must never be interpreted as a disclosure notice.
    init { require(phase != PlaintextExportPhase.SELECT) }

    /** A progress/result acknowledgement is never another write request. */
    fun confirm() {
        if (phase == PlaintextExportPhase.CONFIRM) onExport() else onDismiss()
    }
}

/** The common owner chooses disclosure/result text, button meaning and write-vs-close behavior. */
@Composable
fun PlaintextExportNoticeContent(notice: PlaintextExportNotice) {
    ConfirmationSurfaceContent(ConfirmationSurface.Message(
        title = notice.strings.title(notice.kind),
        message = notice.strings.message(notice),
        confirmLabel = if (notice.phase == PlaintextExportPhase.CONFIRM) notice.strings.exportSecrets else notice.strings.close,
        dismissLabel = notice.strings.cancel,
        onConfirm = notice::confirm,
        onDismiss = notice.onDismiss
    ))
}
