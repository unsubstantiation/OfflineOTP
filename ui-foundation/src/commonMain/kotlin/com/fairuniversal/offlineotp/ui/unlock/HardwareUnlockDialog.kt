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
    transportNotice: String = "Connect the FIDO2 PRF key enrolled for this data directory. PC/SC transport is required. Enter its FIDO PIN if needed and touch the key when prompted. This does not enroll a new key; password unlock remains available.",
    pinLabel: String = "FIDO PIN (optional)",
    confirmLabel: String = "Unlock with enrolled key",
    dismissLabel: String = "Back to password",
    cancelBusyLabel: String = "Cancel attempt",
    busyNotice: String = "Waiting for security key… Cancel abandons this attempt: the PIN is " +
        "discarded, nothing is unlocked, and password unlock stays available."
) {
    var pin by remember(inputKey) { mutableStateOf("") }
    // Cancellation is available while busy, as it is on the phone's busy dialog and the iOS transport
    // dialog: a key that is never touched cannot be allowed to trap the user behind a dead prompt.
    AlertDialog(onDismissRequest = { pin = ""; if (busy) onCancel() else onDismiss() },
        title = { Text(text = "Unlock with security key") },
        text = { Column {
            Text(text = transportNotice)
            OutlinedTextField(value = pin, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) pin = it }, enabled = !busy,
                singleLine = true, label = { Text(text = pinLabel) }, visualTransformation = PasswordVisualTransformation())
            if (busy) Text(text = busyNotice)
            com.fairuniversal.offlineotp.ui.vault.SharedStatusMessage(error)
        } }, confirmButton = { TextButton(enabled = !busy, onClick = {
            val submitted = pin.toCharArray(); pin = ""; onSubmit(submitted)
        }) { Text(text = confirmLabel) } }, dismissButton = { TextButton(onClick = {
            pin = ""
            if (busy) onCancel() else onDismiss()
        }) { Text(text = if (busy) cancelBusyLabel else dismissLabel) } })
}
