package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextAction
import com.fairuniversal.offlineotp.ui.vault.ForestTextField
import com.fairuniversal.offlineotp.ui.vault.SharedDialogFrame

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
    onRestoreSelected: ((String, String, String, String) -> Unit)? = null,
    /**
     * A new-vault password the host already holds — the wizard's step-2 password, when the user chose
     * Restore straight after typing it. Then this dialog asks only for the backup's password instead
     * of making the same person type the new one twice (F24).
     *
     * Null keeps today's behaviour: the dialog owns both fields, which is what the iPhone passes.
     */
    knownNewPassword: String? = null,
    /** This dialog's wording and the shared format picker's: the first-run screen is one surface. */
    strings: com.fairuniversal.offlineotp.ui.vault.BackupDialogStrings =
        com.fairuniversal.offlineotp.ui.vault.BackupDialogWording.of()
) {
    var format by remember { mutableStateOf("auto") }
    var backupPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    fun dismiss() {
        backupPassword = ""
        newPassword = ""
        confirmation = ""
        onDismiss()
    }
    SharedDialogFrame(
        title = strings.newVaultTitle,
        onDismiss = { if (!busy) dismiss() },
        // The dismiss word says what the screen is doing, so a long restore is never a silent dialog.
        dismissLabel = if (busy) strings.restoring else strings.cancel,
        dismissEnabled = !busy,
        confirmLabel = strings.newVaultRestore,
        onConfirm = {
            val backup = backupPassword
            val password = knownNewPassword ?: newPassword
            val confirm = knownNewPassword ?: confirmation
            backupPassword = ""; newPassword = ""; confirmation = ""
            if (onRestoreSelected != null) onRestoreSelected(backup, password, confirm, format)
            else onRestore(backup, password, confirm)
        },
        confirmEnabled = !busy && backupName != null && backupPassword.isNotEmpty()
            && (knownNewPassword != null || (newPassword.isNotEmpty() && newPassword == confirmation)),
        message = error,
        content = {
            if (onRestoreSelected != null) com.fairuniversal.offlineotp.ui.vault.FullBackupFormatSelection(format, busy, strings) { selected ->
                format = selected; backupPassword = ""
            }
            ForestText(strings.newVaultNote)
            if (allowChooseBackup) ForestTextAction(strings.chooseFullBackup, enabled = !busy, onClick = onChooseBackup)
            ForestText(backupName ?: strings.noBackupSelected, modifier = Modifier.padding(vertical = 3.dp))
            // Every readable backup is encrypted, so the password field is never optional.
            ForestTextField(backupPassword, { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) backupPassword = it }, enabled = !busy,
                label = { ForestText(strings.backupPasswordField) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
            // The host's password is used as typed; only the backup's password is asked for again.
            if (knownNewPassword == null) {
                ForestTextField(newPassword, { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) newPassword = it }, enabled = !busy,
                    label = { ForestText(strings.newVaultPasswordField) }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                ForestTextField(confirmation, { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) confirmation = it }, enabled = !busy,
                    label = { ForestText(strings.confirmNewVaultPasswordField) }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
            }
        }
    )
}
