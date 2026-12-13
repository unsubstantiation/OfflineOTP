package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable

enum class ImportResultKind { SSHBOSS, EMAIL, THUNDERBIRD, PASSWORDS, RESTORE, PREFERENCES }

/** Acknowledgement metadata, never an import/install effect or credential draft. */
class ImportResultNotice(
    val kind: ImportResultKind,
    val count: Int,
    val onDismiss: () -> Unit,
    val strings: ImportResultNoticeStrings = ImportResultNoticeStrings()
)

/** One presentation owner for completed import/restore/preferences operations. */
@Composable
fun ImportResultNoticeContent(notice: ImportResultNotice) {
    ConfirmationSurfaceContent(ConfirmationSurface.Message(
        title = notice.strings.title(notice.kind),
        message = notice.strings.message(notice.kind, notice.count),
        confirmLabel = notice.strings.ok,
        dismissLabel = notice.strings.close,
        onConfirm = notice.onDismiss,
        onDismiss = notice.onDismiss
    ))
}
