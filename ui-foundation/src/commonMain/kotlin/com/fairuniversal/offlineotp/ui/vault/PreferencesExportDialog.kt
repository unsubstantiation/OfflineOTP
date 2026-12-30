package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.vault.ForestText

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
    strings: PreferencesExportStrings = PreferencesExportWording.of(),
    progress: SharedProgressStrings = SharedProgressWording.of()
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
            ForestText(text = strings.message)
            if (detail.isNotEmpty()) ForestText(text = detail)
            if (allowBackupPassword) {
                SharedToggleRow(
                    label = strings.backupPasswordLabel,
                    checked = includeBackupPassword,
                    enabled = !busy,
                    onCheckedChange = { includeBackupPassword = it }
                )
            }
            if (busy) ForestText(text = progress.exporting)
        }
    )
}
