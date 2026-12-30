package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextAction
import com.fairuniversal.offlineotp.ui.vault.ForestTextField
import com.fairuniversal.offlineotp.ui.vault.SharedDialogFrame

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
    fun cancel() {
        pin = ""
        onCancel()
    }
    SharedDialogFrame(
        title = strings.title,
        onDismiss = { cancel() },
        dismissLabel = strings.cancel,
        message = error,
        content = {
            ForestText(strings.note)
            ForestTextField(value = pin, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) pin = it },
                enabled = !busy, singleLine = true, label = { ForestText(strings.pinField) }, visualTransformation = PasswordVisualTransformation())
            ForestText(if (nfcAvailable) strings.nfcAvailable else strings.nfcUnavailable)
            ForestText(if (usbAvailable) strings.usbAvailable else strings.usbUnavailable)
            if (busy) ForestText(strings.waiting)
            ForestTextAction(strings.useNfc, enabled = !busy && nfcAvailable, onClick = { submit(false) })
            ForestTextAction(strings.useUsb, enabled = !busy && usbAvailable, onClick = { submit(true) })
        }
    )
}
