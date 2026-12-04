package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds

/** Explicit transport and PIN handoff; no key material or transport authority belongs to Compose. */
@Composable
fun HardwareTransportDialog(busy: Boolean, error: String?, nfcAvailable: Boolean, usbAvailable: Boolean,
    onSubmit: (String, Boolean) -> Unit, onCancel: () -> Unit,
    strings: HardwareTransportStrings = HardwareTransportStrings()) {
    var pin by remember { mutableStateOf("") }
    fun submit(usb: Boolean) {
        if (busy || (if (usb) !usbAvailable else !nfcAvailable)) return
        val value = pin; pin = ""; onSubmit(value, usb)
    }
    AlertDialog(onDismissRequest = { pin = ""; onCancel() }, title = { Text(strings.title) },
        text = { com.fairuniversal.offlineotp.ui.vault.ScrollableDialogBody {
            Text(strings.note)
            OutlinedTextField(value = pin, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) pin = it },
                enabled = !busy, singleLine = true, label = { Text(strings.pinField) }, visualTransformation = PasswordVisualTransformation())
            Text(if (nfcAvailable) strings.nfcAvailable else strings.nfcUnavailable)
            Text(if (usbAvailable) strings.usbAvailable else strings.usbUnavailable)
            if (busy) Text(strings.waiting)
            com.fairuniversal.offlineotp.ui.vault.SharedStatusMessage(error)
            com.fairuniversal.offlineotp.ui.vault.ForestTextAction(strings.useNfc, enabled = !busy && nfcAvailable, onClick = { submit(false) })
            com.fairuniversal.offlineotp.ui.vault.ForestTextAction(strings.useUsb, enabled = !busy && usbAvailable, onClick = { submit(true) })
        } }, confirmButton = {}, dismissButton = { com.fairuniversal.offlineotp.ui.vault.ForestTextAction(strings.cancel, onClick = { pin = ""; onCancel() }) })
}
