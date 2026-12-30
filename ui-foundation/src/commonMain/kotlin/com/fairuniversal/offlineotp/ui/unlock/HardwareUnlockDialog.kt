package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextField
import com.fairuniversal.offlineotp.ui.vault.SharedDialogFrame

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
    strings: HardwareUnlockStrings = HardwareUnlockWording.of()
) {
    var pin by remember(inputKey) { mutableStateOf("") }
    // Cancellation is available while busy, as it is on the phone's busy dialog and the iOS transport
    // dialog: a key that is never touched cannot be allowed to trap the user behind a dead prompt.
    fun cancelOrDismiss() {
        pin = ""
        if (busy) onCancel() else onDismiss()
    }
    SharedDialogFrame(
        title = strings.title,
        onDismiss = { cancelOrDismiss() },
        dismissLabel = if (busy) cancelBusyLabel ?: strings.cancelBusy else dismissLabel ?: strings.dismiss,
        // Cancel stays available while the key is being tried, so a reader that never answers cannot
        // trap the user; only the confirm action stops accepting taps.
        confirmLabel = confirmLabel ?: strings.confirm,
        onConfirm = {
            val submitted = pin.toCharArray(); pin = ""
            onSubmit(submitted)
        },
        confirmEnabled = !busy,
        message = error,
        content = {
            ForestText(text = transportNotice ?: strings.transportNotice)
            ForestTextField(value = pin, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) pin = it }, enabled = !busy,
                singleLine = true, label = { ForestText(text = pinLabel ?: strings.pinLabel) }, visualTransformation = PasswordVisualTransformation())
            if (busy) ForestText(text = busyNotice ?: strings.busyNotice)
        }
    )
}
