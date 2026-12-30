package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextField

@Composable
fun PasswordChangeDialog(inputKey: Any, busy: Boolean, result: String?, invalid: Boolean,
                         onSubmit: (String, String, String) -> Unit, onDismiss: () -> Unit,
                         maxFieldChars: Int, requiresUnlock: Boolean = true, errorText: String? = null,
                         strings: PasswordChangeStrings = PasswordChangeWording.of()) {
    var current by remember(inputKey) { mutableStateOf("") }
    var next by remember(inputKey) { mutableStateOf("") }
    var confirmation by remember(inputKey) { mutableStateOf("") }
    fun clear() { current = ""; next = ""; confirmation = "" }
    val done = result != null
    SharedDialogFrame(
        title = strings.title,
        onDismiss = { if (!busy) { clear(); onDismiss() } },
        confirmLabel = if (done) (if (requiresUnlock) strings.doneUnlock else strings.done)
            else (if (requiresUnlock) strings.submitLocked else strings.submit),
        onConfirm = {
            if (!busy && done) {
                clear(); onDismiss()
            } else if (PasswordChangeAdmission.canSubmit(busy, result, current, next, confirmation, maxFieldChars)) {
                val a = current; val b = next; val c = confirmation; clear(); onSubmit(a, b, c)
            }
        },
        confirmEnabled = !busy && (done || PasswordChangeAdmission.canSubmit(busy, result, current, next, confirmation, maxFieldChars)),
        // A finished rekey has one action, Done; a live one offers the way out until it is submitted.
        dismissLabel = if (!busy && !done) strings.cancel else null,
        message = when {
            errorText != null -> errorText
            !done && !busy && invalid -> strings.invalid
            else -> null
        },
        content = {
            ForestText(text = if (requiresUnlock) strings.noteLocked else strings.noteRekey)
            if (busy) ForestText(text = strings.busy)
            else if (done) ForestText(text = result)
            else {
                RekeyField(strings.currentField, current, maxFieldChars) { current = it }
                RekeyField(strings.nextField, next, maxFieldChars) { next = it }
                RekeyField(strings.confirmField, confirmation, maxFieldChars) { confirmation = it }
            }
        }
    )
}

@Composable
private fun RekeyField(label: String, value: String, maxFieldChars: Int, change: (String) -> Unit) {
    ForestTextField(value = value, onValueChange = { if (it.length <= maxFieldChars) change(it) },
        singleLine = true, label = { ForestText(text = label) }, visualTransformation = PasswordVisualTransformation())
}
