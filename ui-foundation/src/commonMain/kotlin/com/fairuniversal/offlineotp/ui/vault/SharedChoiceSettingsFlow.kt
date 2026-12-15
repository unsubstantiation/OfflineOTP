package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.portable.ChoiceSettingsFlow

/** Hosts attach a common operation; no native form assembly or save-outcome policy. */
@Composable
fun ChoiceSettingsFlowContent(flow: ChoiceSettingsFlow, onSaved: (recreateWindow: Boolean) -> Unit, onDismiss: () -> Unit) {
    var revision by remember(flow) { mutableStateOf(0) }
    @Suppress("UNUSED_VARIABLE") val observed = revision
    if (!flow.available) {
        ConfirmationSurfaceContent(ConfirmationSurface.Message(
            title = flow.strings.title, message = flow.strings.saveFailed,
            confirmLabel = flow.strings.cancel, dismissLabel = flow.strings.cancel,
            onConfirm = { flow.close(); onDismiss() }, onDismiss = { flow.close(); onDismiss() }))
        return
    }
    ConfirmationSurfaceContent(ConfirmationSurface.SingleChoice(
        inputKey = flow, title = flow.strings.title, items = flow.items,
        initialSelected = flow.selectedIndex, confirmLabel = flow.strings.save, dismissLabel = flow.strings.cancel,
        message = flow.introduction, enabledIndices = flow.enabledIndices, busy = flow.submitting, error = flow.error.ifEmpty { null },
        onConfirm = { index ->
            val saved = flow.submit(index)
            revision++
            if (saved) onSaved(flow.recreateWindowOnSave)
        }, onDismiss = { flow.close(); onDismiss() }))
}
