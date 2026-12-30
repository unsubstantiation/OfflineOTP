package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fairuniversal.offlineotp.ui.portable.EncryptedExportInput
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextField

/** Only collects a new backup password. Neither password nor confirmation is saveable. */
@Composable
fun EncryptedExportDialog(inputKey: Any, busy: Boolean, error: String?,
                          onSubmit: (String, String) -> Unit, onDismiss: () -> Unit,
                          onSnapshot: (() -> Unit)? = null,
                          title: String? = null,
                          description: String? = null,
                          strings: BackupDialogStrings = BackupDialogWording.of()) {
    var password by remember(inputKey) { mutableStateOf("") }
    var confirmation by remember(inputKey) { mutableStateOf("") }
    fun clear() { password = ""; confirmation = "" }
    fun dismiss() { clear(); onDismiss() }
    SharedDialogFrame(
        title = title ?: strings.exportTitle,
        onDismiss = { dismiss() },
        confirmLabel = strings.exportAction,
        onConfirm = {
            if (!busy && EncryptedExportInput.valid(password, confirmation)) {
                val first = password; val second = confirmation
                clear()
                onSubmit(first, second)
            }
        },
        confirmEnabled = !busy && EncryptedExportInput.valid(password, confirmation),
        dismissLabel = strings.cancel,
        message = error,
        content = {
            if (onSnapshot != null) {
                ForestText(strings.fullVaultCopyNote)
                ForestTextAction(strings.saveFullVaultCopy, enabled = !busy, onClick = {
                    if (!busy) { clear(); onSnapshot() }
                })
                ForestText(strings.orSeparateExport)
            }
            ForestText(text = description ?: strings.exportDescription)
            ForestTextField(value = password,
                onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) password = it }, enabled = !busy,
                singleLine = true, label = { ForestText(text = strings.backupPasswordField) }, visualTransformation = PasswordVisualTransformation())
            ForestTextField(value = confirmation,
                onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) confirmation = it }, enabled = !busy,
                singleLine = true, label = { ForestText(text = strings.confirmPasswordField) }, visualTransformation = PasswordVisualTransformation())
            if (busy) ForestText(text = strings.exportWorking)
        }
    )
}
