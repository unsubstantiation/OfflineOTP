package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation

@Composable
fun PasswordChangeDialog(inputKey: Any, busy: Boolean, result: String?, invalid: Boolean,
                         onSubmit: (String, String, String) -> Unit, onDismiss: () -> Unit,
                         maxFieldChars: Int, requiresUnlock: Boolean = true, errorText: String? = null,
                         strings: PasswordChangeStrings = PasswordChangeStrings()) {
    var current by remember(inputKey) { mutableStateOf("") }
    var next by remember(inputKey) { mutableStateOf("") }
    var confirmation by remember(inputKey) { mutableStateOf("") }
    fun clear() { current = ""; next = ""; confirmation = "" }
    AlertDialog(onDismissRequest = { if (!busy) { clear(); onDismiss() } },
        title = { Text(text = strings.title) }, text = { ScrollableDialogBody {
            Text(text = if (requiresUnlock) strings.noteLocked else strings.noteRekey)
            if (busy) Text(text = strings.busy)
            else if (result != null) Text(text = result)
            else {
                RekeyField(strings.currentField, current, maxFieldChars) { current = it }
                RekeyField(strings.nextField, next, maxFieldChars) { next = it }
                RekeyField(strings.confirmField, confirmation, maxFieldChars) { confirmation = it }
                SharedStatusMessage(errorText)
                if (errorText == null && invalid) SharedStatusMessage(strings.invalid)
            }
        } }, confirmButton = {
            if (result != null) ForestTextAction(text = if (requiresUnlock) strings.doneUnlock else strings.done, onClick = { clear(); onDismiss() })
            else ForestTextAction(text = if (requiresUnlock) strings.submitLocked else strings.submit, enabled = !busy && current.isNotEmpty() && next.isNotEmpty() && next != current && next == confirmation,
                onClick = { val a = current; val b = next; val c = confirmation; clear(); onSubmit(a, b, c) })
        }, dismissButton = { if (!busy && result == null) ForestTextAction(text = strings.cancel, onClick = { clear(); onDismiss() }) })
}

@Composable
private fun RekeyField(label: String, value: String, maxFieldChars: Int, change: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = { if (it.length <= maxFieldChars) change(it) },
        singleLine = true, label = { Text(text = label) }, visualTransformation = PasswordVisualTransformation())
}
