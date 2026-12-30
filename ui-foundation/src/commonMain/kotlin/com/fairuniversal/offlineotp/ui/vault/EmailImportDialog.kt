package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextField

@Composable
fun EmailImportDialog(inputKey: Any, busy: Boolean, count: Int?, failed: Boolean,
                      onRead: (String) -> Unit, onConfirm: () -> Unit, onDismiss: () -> Unit,
                      strings: EmailImportStrings = EmailImportWording.of()) {
    var password by remember(inputKey) { mutableStateOf("") }
    fun dismiss() { password = ""; onDismiss() }
    SharedDialogFrame(
        title = strings.title,
        onDismiss = { dismiss() },
        confirmLabel = if (count == null) strings.readAction else strings.importAction,
        onConfirm = {
            if (count != null) onConfirm()
            else { val submitted = password; password = ""; onRead(submitted) }
        },
        confirmEnabled = !busy,
        dismissLabel = strings.cancel,
        message = if (failed) strings.failure else null,
        content = {
            ForestText(text = strings.note)
            if (count == null) ForestTextField(value = password,
                onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) password = it }, enabled = !busy,
                singleLine = true, label = { ForestText(text = strings.passwordField) },
                visualTransformation = PasswordVisualTransformation())
            if (busy) ForestText(text = strings.reading)
            if (count != null) ForestText(text = strings.readyLine(count))
        }
    )
}
