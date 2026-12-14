package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.*
import com.fairuniversal.offlineotp.ui.portable.KeyStoreResetFlow
import com.fairuniversal.offlineotp.ui.portable.KeyStoreResetText

@Composable
fun KeyStoreResetFlowContent(flow: KeyStoreResetFlow, onConfirmed: () -> Unit, onDismiss: () -> Unit) {
    var revision by remember(flow) { mutableStateOf(0) }
    @Suppress("UNUSED_VARIABLE") val observed = revision
    DisposableEffect(flow) { onDispose { flow.close() } }
    ConfirmationSurfaceContent(ConfirmationSurface.Message(
        title = flow.text(KeyStoreResetText.TITLE), message = flow.warning,
        confirmLabel = flow.text(KeyStoreResetText.CONFIRM), dismissLabel = flow.text(KeyStoreResetText.CANCEL),
        error = flow.error.ifEmpty { null }, busy = flow.submitting,
        onConfirm = { val accepted = flow.confirm(); revision++; if (accepted) onConfirmed() },
        onDismiss = { flow.close(); onDismiss() }))
}
