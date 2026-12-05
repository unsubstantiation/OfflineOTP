package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds

@Composable
fun HardwareUnlockDialog(
    busy: Boolean,
    error: String?,
    onSubmit: (CharArray) -> Unit,
    onDismiss: () -> Unit,
    onCancel: () -> Unit = onDismiss,
    inputKey: Any = Unit,
    transportNotice: String? = null,
    pinLabel: String? = null,
    confirmLabel: String? = null,
    dismissLabel: String? = null,
    cancelBusyLabel: String? = null,
    busyNotice: String? = null,
    strings: HardwareUnlockStrings = HardwareUnlockStrings()
) {
    var pin by remember(inputKey) { mutableStateOf("") }
    // Cancellation is available while busy, as it is on the phone's busy dialog and the iOS transport
    // dialog: a key that is never touched cannot be allowed to trap the user behind a dead prompt.
    AlertDialog(onDismissRequest = { pin = ""; if (busy) onCancel() else onDismiss() },
        title = { Text(text = strings.title) },
        text = { Column {
            Text(text = transportNotice ?: strings.transportNotice)
            OutlinedTextField(value = pin, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) pin = it }, enabled = !busy,
                singleLine = true, label = { Text(text = pinLabel ?: strings.pinLabel) }, visualTransformation = PasswordVisualTransformation())
            if (busy) Text(text = busyNotice ?: strings.busyNotice)
            com.fairuniversal.offlineotp.ui.vault.SharedStatusMessage(error)
        } }, confirmButton = { TextButton(enabled = !busy, onClick = {
            val submitted = pin.toCharArray(); pin = ""; onSubmit(submitted)
        }) { Text(text = confirmLabel ?: strings.confirm) } }, dismissButton = { TextButton(onClick = {
            pin = ""
            if (busy) onCancel() else onDismiss()
        }) { Text(text = if (busy) cancelBusyLabel ?: strings.cancelBusy else dismissLabel ?: strings.dismiss) } })
}
