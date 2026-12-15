package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.portable.BackupSourceFlow
import com.fairuniversal.offlineotp.ui.portable.BackupSourceStage

/** One composition owns both source selection and explicit legacy deletion consent. */
@Composable
fun BackupSourceFlowContent(flow: BackupSourceFlow, onSaved: () -> Unit, onDismiss: () -> Unit) {
    var revision by remember(flow) { mutableStateOf(0) }
    @Suppress("UNUSED_VARIABLE") val observed = revision
    fun complete(saved: Boolean) { revision++; if (saved) onSaved() }
    when (flow.stage) {
        BackupSourceStage.CHOOSE -> ConfirmationSurfaceContent(ConfirmationSurface.SingleChoice(
            inputKey = flow, title = flow.title, message = flow.introduction,
            items = flow.items, initialSelected = flow.selectedIndex,
            confirmLabel = flow.saveLabel, dismissLabel = flow.cancelLabel,
            busy = flow.submitting, error = flow.error.ifEmpty { null },
            onConfirm = { complete(flow.submit(it)) }, onDismiss = { flow.close(); onDismiss() }))
        BackupSourceStage.REMOVE_LEGACY -> ConfirmationSurfaceContent(ConfirmationSurface.Message(
            title = flow.title, message = flow.introduction,
            confirmLabel = flow.saveLabel, dismissLabel = flow.cancelLabel,
            busy = flow.submitting, error = flow.error.ifEmpty { null },
            onConfirm = { complete(flow.confirmLegacyRemoval()) }, onDismiss = { flow.close(); onDismiss() }))
    }
}
