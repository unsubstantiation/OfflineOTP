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
    AlertDialog(onDismissRequest = { if (!busy) { pin = ""; onDismiss() } },
        title = { Text(text = title ?: strings.title) },
        text = { Column {
            Text(text = primaryWarning ?: strings.primaryWarning)
            if (!secondary.isNullOrEmpty()) Text(text = secondary)
            if (busy) Text(text = busyLabel ?: strings.busyLabel)
            else if (result != null) Text(text = result)
            else OutlinedTextField(value = pin, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) pin = it },
                singleLine = true, label = { Text(text = pinLabel ?: strings.pinLabel) }, visualTransformation = PasswordVisualTransformation())
        } }, confirmButton = {
            if (result != null) TextButton(onClick = { pin = ""; onDismiss() }) { Text(text = doneLabel ?: strings.doneLabel) }
            else TextButton(enabled = !busy, onClick = {
                val submitted = pin.toCharArray(); pin = ""; onSubmit(submitted)
            }) { Text(text = submitLabel ?: strings.submitLabel) }
        }, dismissButton = { if (!busy && result == null) TextButton(onClick = { pin = ""; onDismiss() }) { Text(text = cancelLabel ?: strings.cancelLabel) } })
}
