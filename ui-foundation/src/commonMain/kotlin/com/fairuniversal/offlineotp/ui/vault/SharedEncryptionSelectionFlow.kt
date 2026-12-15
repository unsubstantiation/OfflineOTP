package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.*
import com.fairuniversal.offlineotp.ui.portable.*

@Composable
fun EncryptionSelectionFlowContent(flow: EncryptionSelectionFlow,
    onSelected: (EncryptionSelectionAction) -> Unit, onDismiss: () -> Unit) {
    var revision by remember(flow) { mutableStateOf(0) }
    @Suppress("UNUSED_VARIABLE") val observed = revision
    DisposableEffect(flow) { onDispose { flow.close() } }
    fun complete(action: EncryptionSelectionAction?) { revision++; if (action != null) onSelected(action) }
    when (flow.stage) {
        EncryptionSelectionStage.CHOOSE -> ConfirmationSurfaceContent(ConfirmationSurface.SingleChoice(
            inputKey = flow, title = flow.text(EncryptionSelectionText.TITLE), items = flow.items,
            initialSelected = flow.selectedIndex, message = flow.introduction, enabledIndices = flow.enabledIndices,
            confirmLabel = flow.text(EncryptionSelectionText.CONFIRM), dismissLabel = flow.text(EncryptionSelectionText.CANCEL),
            busy = flow.submitting, error = flow.error.ifEmpty { null },
            onConfirm = { complete(flow.submit(it)) }, onDismiss = { flow.close(); onDismiss() }))
        EncryptionSelectionStage.CONFIRM -> ConfirmationSurfaceContent(ConfirmationSurface.Message(
            title = flow.text(EncryptionSelectionText.WARNING_TITLE), message = flow.text(EncryptionSelectionText.WARNING),
            confirmLabel = flow.text(EncryptionSelectionText.CONFIRM), dismissLabel = flow.text(EncryptionSelectionText.CANCEL),
            busy = flow.submitting, error = flow.error.ifEmpty { null },
            onConfirm = { complete(flow.confirm()) }, onDismiss = { flow.close(); onDismiss() }))
    }
}
