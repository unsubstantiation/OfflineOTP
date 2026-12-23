package com.fairuniversal.offlineotp.ui.vault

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
fun SshBossImportDialog(inputKey: Any, busy: Boolean, count: Int?, failed: Boolean, keySelected: Boolean,
                       onChooseKey: () -> Unit, onClearKey: () -> Unit,
                       onRead: (String) -> Unit, onConfirm: (Set<Int>) -> Unit, onDismiss: () -> Unit, choices: List<String>,
                       secretLabel: String? = null,
                       allowKeyFileSelection: Boolean = true,
                       strings: SshBossImportStrings = SshBossImportWording.of()) {
    var selected by remember(inputKey, count) { mutableStateOf<Set<Int>>(emptySet()) }
    var password by remember(inputKey) { mutableStateOf("") }
    fun dismiss() { password = ""; onDismiss() }
    SharedDialogFrame(
        title = strings.title,
        onDismiss = { dismiss() },
        confirmLabel = if (count == null) strings.readAction else strings.importAction,
        onConfirm = {
            if (!busy) {
                if (count != null) {
                    com.fairuniversal.offlineotp.ui.portable.ImportSelectionPolicy.indices(selected.toList(), choices.size)
                        ?.let { onConfirm(it.toSet()) }
                } else { val submitted = password; password = ""; onRead(submitted) }
            }
        },
        confirmEnabled = !busy && (count == null ||
            com.fairuniversal.offlineotp.ui.portable.ImportSelectionPolicy.indices(selected.toList(), choices.size) != null),
        dismissLabel = strings.cancel,
        message = if (failed) (if (count == null) strings.readFailed else strings.saveFailed) else null,
        content = {
            Text(text = strings.note)
            if (count == null) {
                OutlinedTextField(value = password,
                    onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) password = it }, enabled = !busy,
                    singleLine = true, label = { Text(text = secretLabel ?: strings.secretLabel) },
                    visualTransformation = PasswordVisualTransformation())
                if (allowKeyFileSelection) {
                    Text(text = if (keySelected) strings.keySelected else strings.keyPrompt)
                    ForestTextAction(text = strings.chooseKey, enabled = !busy, onClick = onChooseKey)
                    if (keySelected) ForestTextAction(text = strings.clearKey, enabled = !busy, onClick = onClearKey)
                }
            }
            if (busy) Text(text = strings.reading)
            if (count != null) SshBossChoices(choices, selected, !busy) { selected = it }
            if (count != null) Text(text = strings.readyLine(count))
        }
    )
}
