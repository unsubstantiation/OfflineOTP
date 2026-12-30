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
fun SshBossImportDialog(inputKey: Any, busy: Boolean, count: Int?, failed: Boolean,
                       onRead: (String) -> Unit, onConfirm: (Set<Int>) -> Unit, onDismiss: () -> Unit, choices: List<String>,
                       secretLabel: String? = null,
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
            ForestText(text = strings.note)
            if (count == null) {
                ForestTextField(value = password,
                    onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) password = it }, enabled = !busy,
                    singleLine = true, label = { ForestText(text = secretLabel ?: strings.secretLabel) },
                    visualTransformation = PasswordVisualTransformation())
            }
            if (busy) ForestText(text = strings.reading)
            if (count != null) SshBossChoices(choices, selected, !busy) { selected = it }
            if (count != null) ForestText(text = strings.readyLine(count))
        }
    )
}
