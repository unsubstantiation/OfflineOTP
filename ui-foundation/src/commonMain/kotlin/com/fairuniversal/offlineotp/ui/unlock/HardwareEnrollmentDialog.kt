package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.vault.SharedDialogFrame

@Composable
fun HardwareEnrollmentDialog(
    inputKey: Any,
    busy: Boolean,
    result: String?,
    onSubmit: (CharArray) -> Unit,
    onDismiss: () -> Unit,
    title: String? = null,
    primaryWarning: String? = null,
    secondaryWarning: String? = null,
    pinLabel: String? = null,
    busyLabel: String? = null,
    submitLabel: String? = null,
    cancelLabel: String? = null,
    doneLabel: String? = null,
    hideSecondaryWarning: Boolean = false,
    strings: HardwareEnrollmentStrings = HardwareEnrollmentStrings()
) {
    var pin by remember(inputKey) { mutableStateOf("") }
    val secondary = when {
        hideSecondaryWarning -> null
        secondaryWarning != null -> secondaryWarning
        else -> strings.secondaryWarning
    }
    fun close() {
        if (busy) return
        pin = ""
        onDismiss()
    }
    val enrolled = result != null
    SharedDialogFrame(
        title = title ?: strings.title,
        onDismiss = { close() },
        confirmLabel = if (enrolled) doneLabel ?: strings.doneLabel else submitLabel ?: strings.submitLabel,
        onConfirm = {
            if (enrolled) {
                pin = ""
                onDismiss()
            } else {
                val submitted = pin.toCharArray()
                pin = ""
                onSubmit(submitted)
            }
        },
        confirmEnabled = enrolled || !busy,
        // Once the key is enrolled the only way out is Done, as it was before the frame.
        dismissLabel = if (enrolled) null else cancelLabel ?: strings.cancelLabel,
        dismissEnabled = !busy,
        content = {
            Text(text = primaryWarning ?: strings.primaryWarning)
            if (!secondary.isNullOrEmpty()) Text(text = secondary)
            if (busy) Text(text = busyLabel ?: strings.busyLabel)
            else if (enrolled) Text(text = result)
            else OutlinedTextField(value = pin, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) pin = it },
                singleLine = true, label = { Text(text = pinLabel ?: strings.pinLabel) }, visualTransformation = PasswordVisualTransformation())
        }
    )
}
