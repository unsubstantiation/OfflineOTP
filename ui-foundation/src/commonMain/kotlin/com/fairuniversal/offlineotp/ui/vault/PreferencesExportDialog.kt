package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** Export disclosure shared by all hosts. Only Android can opt in to a saved backup password.
 * Hosts revalidate the live session before serialising settings or opening a native picker.
 */
@Composable
fun PreferencesExportDialog(
    inputKey: Any,
    onConfirm: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    allowBackupPassword: Boolean = false,
    errorText: String? = null,
    detail: String = "",
    busy: Boolean = false,
    strings: PreferencesExportStrings = PreferencesExportStrings(),
    progress: SharedProgressStrings = SharedProgressStrings()
) {
    var includeBackupPassword by remember(inputKey) { mutableStateOf(false) }
    SharedDialogFrame(
        title = strings.title,
        onDismiss = { includeBackupPassword = false; onDismiss() },
        confirmLabel = strings.confirmLabel,
        onConfirm = {
            val include = allowBackupPassword && includeBackupPassword
            includeBackupPassword = false
            onConfirm(include)
        },
        confirmEnabled = !busy,
        dismissLabel = strings.dismissLabel,
        message = errorText,
        content = {
            Text(text = strings.message)
            if (detail.isNotEmpty()) Text(text = detail)
            if (allowBackupPassword) {
                Row {
                    Checkbox(enabled = !busy, checked = includeBackupPassword, onCheckedChange = { includeBackupPassword = it })
                    Text(text = strings.backupPasswordLabel)
                }
            }
            if (busy) Text(text = progress.exporting)
        }
    )
}
