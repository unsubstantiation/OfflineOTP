package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.portable.NumericSettingsFlow

@Composable
fun NumericSettingsFlowContent(flow: NumericSettingsFlow, onSaved: () -> Unit, onDismiss: () -> Unit) {
    var revision by remember(flow) { mutableStateOf(0) }
    @Suppress("UNUSED_VARIABLE") val observed = revision
    EntryCounterDialog(
        inputKey = flow, initialCounter = flow.draft, title = flow.strings.title,
        inputLabel = flow.strings.inputLabel, confirmLabel = flow.strings.save, dismissLabel = flow.strings.cancel,
        isValid = flow::valid, busy = flow.submitting, error = flow.error.ifEmpty { null }, clearOnSubmit = false,
        onSubmit = { text ->
            val saved = flow.submit(text)
            revision++
            if (saved) onSaved()
        }, onDismiss = { flow.close(); onDismiss() })
}
