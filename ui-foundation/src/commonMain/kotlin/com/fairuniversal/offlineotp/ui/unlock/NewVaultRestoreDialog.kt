package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds

/** First-run full restore: decrypt a portable backup, then protect the new local vault with a new password. */
@Composable
fun NewVaultRestoreDialog(
    backupName: String?,
    busy: Boolean,
    error: String?,
    onChooseBackup: () -> Unit,
    allowChooseBackup: Boolean = true,
    onRestore: (backupPassword: String, newVaultPassword: String, confirmation: String) -> Unit,
    onDismiss: () -> Unit,
    onRestoreSelected: ((String, String, String, String, String) -> Unit)? = null,
    /** This dialog's wording and the shared format picker's: the first-run screen is one surface. */
    strings: com.fairuniversal.offlineotp.ui.vault.BackupDialogStrings =
        com.fairuniversal.offlineotp.ui.vault.BackupDialogStrings()
) {
    var format by remember { mutableStateOf("vault-copy") }
    var variant by remember { mutableStateOf("encrypted") }
    var backupPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    fun dismiss() {
        backupPassword = ""
        newPassword = ""
        confirmation = ""
        onDismiss()
    }
    AlertDialog(
        onDismissRequest = { if (!busy) dismiss() },
        title = { Text(strings.newVaultTitle) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (onRestoreSelected != null) com.fairuniversal.offlineotp.ui.vault.FullBackupFormatSelection(format, variant, busy, strings) { selected, encoding ->
                    format = selected; variant = encoding; backupPassword = ""
                }
                Text(strings.newVaultNote)
                if (allowChooseBackup) TextButton(onClick = onChooseBackup, enabled = !busy) {
                    Text(strings.chooseFullBackup)
                }
                Text(backupName ?: strings.noBackupSelected, modifier = Modifier.padding(vertical = 6.dp))
                if (!(onRestoreSelected != null && format == "andotp" && variant == "plain")) OutlinedTextField(backupPassword, { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) backupPassword = it }, enabled = !busy,
                    label = { Text(strings.backupPasswordField) }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(newPassword, { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) newPassword = it }, enabled = !busy,
                    label = { Text(strings.newVaultPasswordField) }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(confirmation, { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) confirmation = it }, enabled = !busy,
                    label = { Text(strings.confirmNewVaultPasswordField) }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                com.fairuniversal.offlineotp.ui.vault.SharedStatusMessage(error, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton(onClick = {
            val backup = backupPassword; val password = newPassword; val confirm = confirmation
            backupPassword = ""; newPassword = ""; confirmation = ""
            if (onRestoreSelected != null) onRestoreSelected(backup, password, confirm, format, variant)
            else onRestore(backup, password, confirm)
        }, enabled = !busy && backupName != null && (backupPassword.isNotEmpty() || onRestoreSelected != null && format == "andotp" && variant == "plain")
            && newPassword.isNotEmpty() && newPassword == confirmation) { Text(strings.newVaultRestore) } },
        dismissButton = { TextButton(enabled = !busy, onClick = { dismiss() }) { Text(if (busy) strings.restoring else strings.cancel) } }
    )
}
