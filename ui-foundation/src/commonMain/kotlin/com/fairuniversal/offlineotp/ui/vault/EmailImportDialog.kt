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
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds

@Composable
fun EmailImportDialog(inputKey: Any, busy: Boolean, count: Int?, failed: Boolean,
                      onRead: (String) -> Unit, onConfirm: () -> Unit, onDismiss: () -> Unit,
                      strings: EmailImportStrings = EmailImportStrings()) {
    var password by remember(inputKey) { mutableStateOf("") }
    fun dismiss() { password = ""; onDismiss() }
    AlertDialog(onDismissRequest = { dismiss() }, title = { Text(text = strings.title) },
        text = { ScrollableDialogBody {
            Text(text = strings.note)
            if (count == null) OutlinedTextField(value = password,
                onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) password = it }, enabled = !busy,
                singleLine = true, label = { Text(text = strings.passwordField) },
                visualTransformation = PasswordVisualTransformation())
            if (busy) Text(text = strings.reading)
            if (count != null) Text(text = strings.readyLine(count))
            if (failed) SharedStatusMessage(strings.failure)
        } },
        confirmButton = { ForestTextAction(text = if (count == null) strings.readAction else strings.importAction, enabled = !busy,
            onClick = {
                if (count != null) onConfirm()
                else { val submitted = password; password = ""; onRead(submitted) }
            }) },
        dismissButton = { ForestTextAction(text = strings.cancel, onClick = { dismiss() }) })
}
