package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.portable.BackupSourceFlow

/** Selects what protects future backups. */
@Composable
fun BackupSourceFlowContent(flow: BackupSourceFlow, onSaved: () -> Unit, onDismiss: () -> Unit) {
    var revision by remember(flow) { mutableStateOf(0) }
    @Suppress("UNUSED_VARIABLE") val observed = revision
    ConfirmationSurfaceContent(ConfirmationSurface.SingleChoice(
        inputKey = flow, title = flow.title, message = flow.introduction,
        items = flow.items, initialSelected = flow.selectedIndex,
        confirmLabel = flow.saveLabel, dismissLabel = flow.cancelLabel,
        busy = flow.submitting, error = flow.error.ifEmpty { null },
        onConfirm = { val saved = flow.submit(it); revision++; if (saved) onSaved() },
        onDismiss = { flow.close(); onDismiss() }))
}
