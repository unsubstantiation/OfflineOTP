package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextField

/** App-owned capture consent/configuration; the host owns the actual camera and cancellation. */
@Composable
fun CameraCaptureDialog(inputKey: Any, defaultDevice: String, onCapture: (String) -> Unit, onDismiss: () -> Unit,
                        strings: CameraCaptureStrings = CameraCaptureStrings()) {
    var device by remember(inputKey) { mutableStateOf(defaultDevice) }
    SharedDialogFrame(
        title = strings.title,
        onDismiss = onDismiss,
        confirmLabel = strings.captureAction,
        onConfirm = { if (CameraCapturePolicy.validDevice(device)) onCapture(device) },
        confirmEnabled = CameraCapturePolicy.validDevice(device),
        dismissLabel = strings.cancel,
        content = {
            ForestText(strings.note)
            ForestText(strings.requirements)
            ForestTextField(value = device, onValueChange = { if (it.length <= 256 && it.none(Char::isISOControl)) device = it },
                label = { ForestText(strings.deviceField) }, singleLine = true)
        }
    )
}
