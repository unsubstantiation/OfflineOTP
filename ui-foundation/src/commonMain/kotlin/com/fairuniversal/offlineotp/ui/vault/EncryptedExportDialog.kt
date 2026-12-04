package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.Column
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

/** Only collects a new backup password. Neither password nor confirmation is saveable. */
@Composable
fun EncryptedExportDialog(inputKey: Any, busy: Boolean, error: String?,
                          onSubmit: (String, String) -> Unit, onDismiss: () -> Unit,
                          onSnapshot: (() -> Unit)? = null,
                          onMigrateAndSnapshot: ((String) -> Unit)? = null,
                          title: String? = null,
                          description: String? = null,
                          strings: BackupDialogStrings = BackupDialogStrings()) {
    var password by remember(inputKey) { mutableStateOf("") }
    var confirmation by remember(inputKey) { mutableStateOf("") }
    var recoveryPassword by remember(inputKey) { mutableStateOf("") }
    var migrating by remember(inputKey) { mutableStateOf(false) }
    fun clear() { password = ""; confirmation = ""; recoveryPassword = "" }
    fun dismiss() { clear(); onDismiss() }
    AlertDialog(onDismissRequest = { dismiss() }, title = { Text(text = title ?: strings.exportTitle) },
        text = { ScrollableDialogBody {
            if (onSnapshot != null) {
                Text(strings.fullVaultCopyNote)
                ForestTextAction(strings.saveFullVaultCopy, enabled = !busy, onClick = {
                    clear(); onSnapshot()
                })
                if (onMigrateAndSnapshot != null) {
                    ForestTextAction(strings.migrateLegacyFirst, enabled = !busy, onClick = {
                        clear(); migrating = !migrating
                    })
                    if (migrating) {
                        Text(strings.migrateNote)
                        OutlinedTextField(value = recoveryPassword,
                            onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) recoveryPassword = it },
                            enabled = !busy, singleLine = true, label = { Text(strings.currentRecoveryPassword) }, visualTransformation = PasswordVisualTransformation())
                        ForestTextAction(strings.migrateAndSave, enabled = !busy && recoveryPassword.isNotEmpty(), onClick = {
                            val current = recoveryPassword; clear(); onMigrateAndSnapshot(current)
                        })
                    }
                }
                Text(strings.orSeparateExport)
            }
            Text(text = description ?: strings.exportDescription)
            OutlinedTextField(value = password,
                onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) password = it }, enabled = !busy,
                singleLine = true, label = { Text(text = strings.backupPasswordField) }, visualTransformation = PasswordVisualTransformation())
            OutlinedTextField(value = confirmation,
                onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) confirmation = it }, enabled = !busy,
                singleLine = true, label = { Text(text = strings.confirmPasswordField) }, visualTransformation = PasswordVisualTransformation())
            SharedStatusMessage(error)
            if (busy) Text(text = strings.exportWorking)
        } },
        confirmButton = { ForestTextAction(text = strings.exportAction, enabled = !busy && password.isNotEmpty() && password == confirmation,
            onClick = {
                val first = password; val second = confirmation
                clear()
                onSubmit(first, second)
            }) },
        dismissButton = { ForestTextAction(text = strings.cancel, onClick = { dismiss() }) })
}
