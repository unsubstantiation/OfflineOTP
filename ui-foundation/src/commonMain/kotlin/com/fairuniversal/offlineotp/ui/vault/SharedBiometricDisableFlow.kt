package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.*
import com.fairuniversal.offlineotp.ui.portable.BiometricDisableFlow
import com.fairuniversal.offlineotp.ui.portable.BiometricDisableText

@Composable
fun BiometricDisableFlowContent(flow: BiometricDisableFlow, onDisabled: (String) -> Unit, onDismiss: () -> Unit) {
    var revision by remember(flow) { mutableStateOf(0) }
    @Suppress("UNUSED_VARIABLE") val observed = revision
    DisposableEffect(flow) { onDispose { flow.close() } }
    if (!flow.available) return
    ConfirmationSurfaceContent(ConfirmationSurface.Message(
        title = flow.text(BiometricDisableText.TITLE), message = flow.text(BiometricDisableText.WARNING),
        confirmLabel = flow.text(BiometricDisableText.CONFIRM), dismissLabel = flow.text(BiometricDisableText.CANCEL),
        busy = flow.submitting, error = flow.error.ifEmpty { null },
        onConfirm = {
            val saved = flow.confirm()
            revision++
            if (saved) onDisabled(flow.text(BiometricDisableText.COMPLETE))
        }, onDismiss = { flow.close(); onDismiss() }))
}
