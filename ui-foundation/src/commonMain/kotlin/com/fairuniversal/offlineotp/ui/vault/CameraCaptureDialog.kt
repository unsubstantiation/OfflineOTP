package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** App-owned capture consent/configuration; the host owns the actual camera and cancellation. */
@Composable
fun CameraCaptureDialog(inputKey: Any, defaultDevice: String, onCapture: (String) -> Unit, onDismiss: () -> Unit,
                        strings: CameraCaptureStrings = CameraCaptureStrings()) {
    var device by remember(inputKey) { mutableStateOf(defaultDevice) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(strings.title) },
        text = { ScrollableDialogBody {
            Text(strings.note)
            Text(strings.requirements)
            OutlinedTextField(value = device, onValueChange = { if (it.length <= 256 && it.none(Char::isISOControl)) device = it },
                label = { Text(strings.deviceField) }, singleLine = true)
        } }, confirmButton = { ForestTextAction(strings.captureAction, enabled = device.isNotBlank(), onClick = { onCapture(device) }) },
        dismissButton = { ForestTextAction(strings.cancel, onClick = onDismiss) })
}
