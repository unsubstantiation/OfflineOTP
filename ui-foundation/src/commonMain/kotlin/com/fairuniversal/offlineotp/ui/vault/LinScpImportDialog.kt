package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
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
fun LinScpImportDialog(inputKey: Any, busy: Boolean, count: Int?, failed: Boolean, keySelected: Boolean,
                       onChooseKey: () -> Unit, onClearKey: () -> Unit,
                       onRead: (String) -> Unit, onConfirm: (Set<Int>) -> Unit, onDismiss: () -> Unit, choices: List<String>,
                       secretLabel: String = "Vault password (blank for unencrypted backups)",
                       allowKeyFileSelection: Boolean = true,
                       strings: LinScpImportStrings = LinScpImportStrings()) {
    var selected by remember(inputKey, count) { mutableStateOf<Set<Int>>(emptySet()) }
    var password by remember(inputKey) { mutableStateOf("") }
    fun dismiss() { password = ""; onDismiss() }
    AlertDialog(onDismissRequest = { dismiss() }, title = { Text(text = strings.title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(text = strings.note)
            if (count == null) {
                OutlinedTextField(value = password,
                    onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) password = it }, enabled = !busy,
                    singleLine = true, label = { Text(text = secretLabel) },
                    visualTransformation = PasswordVisualTransformation())
                if (allowKeyFileSelection) {
                    Text(text = if (keySelected) strings.keySelected else strings.keyPrompt)
                    ForestTextAction(text = strings.chooseKey, enabled = !busy, onClick = onChooseKey)
                    if (keySelected) ForestTextAction(text = strings.clearKey, enabled = !busy, onClick = onClearKey)
                }
            }
            if (busy) Text(text = strings.reading)
            if (count != null) LinScpChoices(choices, selected, !busy) { selected = it }
            if (count != null) Text(text = strings.readyLine(count))
            if (failed) SharedStatusMessage(if (count == null) strings.readFailed else strings.saveFailed)
        } },
        confirmButton = { ForestTextAction(text = if (count == null) strings.readAction else strings.importAction, enabled = !busy && (count == null || selected.isNotEmpty()),
            onClick = {
                if (count != null) onConfirm(selected)
                else { val submitted = password; password = ""; onRead(submitted) }
            }) },
        dismissButton = { ForestTextAction(text = strings.cancel, onClick = { dismiss() }) })
}
