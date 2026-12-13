package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.portable.PortableEntryDialogKind
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds

/**
 * Shared entry-action dialog router across Android, Desktop and iOS.
 *
 * Hosts own session/generation checks and vault mutations; this composable owns only the shared
 * PIN-entry and counter/delete confirmation presentation.
 */
@Composable
fun SharedVaultEntryDialog(
    kind: PortableEntryDialogKind,
    entryId: Long,
    inputKey: Any,
    failed: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    onPinSubmit: (String) -> Unit,
    pinTitle: String? = null,
    pinLabel: String? = null,
    pinConfirmLabel: String? = null,
    pinFailure: String? = null,
    pinMaxLength: Int = PortableInputBounds.MAX_TAG_CHARS,
    counterTitle: String? = null,
    counterMessage: String? = null,
    counterConfirmLabel: String? = null,
    counterFailure: String? = null,
    deleteTitle: String? = null,
    deleteMessage: String? = null,
    deleteConfirmLabel: String? = null,
    deleteFailure: String? = null,
    cancelLabel: String? = null,
    strings: SharedVaultEntryStrings = SharedVaultEntryStrings()
) {
    val cancel = cancelLabel ?: strings.cancel
    when (kind) {
        PortableEntryDialogKind.PIN -> EntryActionSurfaceContent(EntryActionSurface.Pin(
            entryId = entryId,
            title = pinTitle ?: strings.pinTitle,
            inputLabel = pinLabel ?: strings.pinLabel,
            confirmLabel = pinConfirmLabel ?: strings.pinConfirm,
            dismissLabel = cancel,
            maxLength = pinMaxLength,
            onSubmit = onPinSubmit,
            onDismiss = onDismiss,
            error = if (failed) pinFailure ?: strings.pinFailure else null,
            inputKey = inputKey
        ))
        PortableEntryDialogKind.COUNTER -> ConfirmationSurfaceContent(ConfirmationSurface.Message(
            title = counterTitle ?: strings.counterTitle,
            message = counterMessage ?: strings.counterMessage,
            confirmLabel = counterConfirmLabel ?: strings.counterConfirm,
            dismissLabel = cancel,
            onConfirm = onConfirm,
            onDismiss = onDismiss,
            error = if (failed) counterFailure ?: strings.counterFailure else null
        ))
        PortableEntryDialogKind.DELETE -> ConfirmationSurfaceContent(ConfirmationSurface.Message(
            title = deleteTitle ?: strings.deleteTitle,
            message = deleteMessage ?: strings.deleteMessage,
            confirmLabel = deleteConfirmLabel ?: strings.deleteConfirm,
            dismissLabel = cancel,
            onConfirm = onConfirm,
            onDismiss = onDismiss,
            error = if (failed) deleteFailure ?: strings.deleteFailure else null
        ))
    }
}
