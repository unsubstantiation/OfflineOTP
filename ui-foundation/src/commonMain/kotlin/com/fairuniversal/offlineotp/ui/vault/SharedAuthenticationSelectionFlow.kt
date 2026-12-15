package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.*
import com.fairuniversal.offlineotp.ui.portable.AuthenticationSelectionAction
import com.fairuniversal.offlineotp.ui.portable.AuthenticationSelectionFlow
import com.fairuniversal.offlineotp.ui.portable.AuthenticationSelectionText

@Composable
fun AuthenticationSelectionFlowContent(flow: AuthenticationSelectionFlow,
    onSelected: (AuthenticationSelectionAction) -> Unit, onDismiss: () -> Unit) {
    var revision by remember(flow) { mutableStateOf(0) }
    @Suppress("UNUSED_VARIABLE") val observed = revision
    DisposableEffect(flow) { onDispose { flow.close() } }
    ConfirmationSurfaceContent(ConfirmationSurface.SingleChoice(
        inputKey = flow, title = flow.text(AuthenticationSelectionText.TITLE),
        items = flow.items, initialSelected = flow.selectedIndex,
        confirmLabel = flow.text(AuthenticationSelectionText.CONFIRM), dismissLabel = flow.text(AuthenticationSelectionText.CANCEL),
        busy = flow.submitting, error = flow.error.ifEmpty { null },
        onConfirm = { index ->
            val action = flow.submit(index)
            revision++
            if (action != null) onSelected(action)
        }, onDismiss = { flow.close(); onDismiss() }))
}
