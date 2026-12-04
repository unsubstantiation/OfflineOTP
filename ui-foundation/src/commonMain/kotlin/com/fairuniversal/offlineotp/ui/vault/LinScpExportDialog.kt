package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds

const val LINSCP_PLAIN_WARNING = "Warning: Exported secrets will be accessible by software on your device."

@Composable
fun LinScpChoices(choices: List<String>, selected: Set<Int>, enabled: Boolean,
                  strings: LinScpExportStrings = LinScpExportStrings(), change: (Set<Int>) -> Unit) {
    Text(strings.choicesNote)
    choices.forEachIndexed { index, label ->
        Row {
            Checkbox(checked = index in selected, enabled = enabled, onCheckedChange = { checked ->
                change(if (checked) selected + index else selected - index)
            })
            Text(label)
        }
    }
}

@Composable
fun LinScpExportDialog(inputKey: Any, choices: List<String>, busy: Boolean, error: String?,
                      onSubmit: (Set<Int>, Boolean, String, String) -> Unit, onDismiss: () -> Unit,
                      strings: LinScpExportStrings = LinScpExportStrings()) {
    var selected by remember(inputKey) { mutableStateOf<Set<Int>>(emptySet()) }
    var plainText by remember(inputKey) { mutableStateOf(false) }
    var password by remember(inputKey) { mutableStateOf("") }
    var confirmation by remember(inputKey) { mutableStateOf("") }
    fun dismiss() { password = ""; confirmation = ""; onDismiss() }
    AlertDialog(onDismissRequest = { dismiss() }, title = { Text(strings.title) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            if (choices.isEmpty()) Text(strings.nothingToExport)
            LinScpChoices(choices, selected, !busy, strings = strings) { selected = it }
            Row {
                Checkbox(checked = plainText, enabled = !busy, onCheckedChange = { plainText = it; password = ""; confirmation = "" })
                Text(strings.plainTextOption)
            }
            Text(strings.plainWarning)
            Text(if (plainText) strings.plainWriteNote else strings.encryptedWriteNote)
            if (!plainText) {
                OutlinedTextField(value = password, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) password = it }, enabled = !busy,
                    label = { Text(strings.exportPasswordField) }, visualTransformation = PasswordVisualTransformation())
                OutlinedTextField(value = confirmation, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) confirmation = it }, enabled = !busy,
                    label = { Text(strings.confirmPasswordField) }, visualTransformation = PasswordVisualTransformation())
            }
            SharedStatusMessage(error)
            if (busy) Text(strings.working)
        }
    }, confirmButton = { ForestTextAction(strings.exportAction, enabled = !busy && selected.isNotEmpty() && (plainText || (password.isNotEmpty() && password == confirmation)), onClick = {
        val first = password; val second = confirmation; password = ""; confirmation = ""
        onSubmit(selected, plainText, first, second)
    }) }, dismissButton = { ForestTextAction(strings.cancel, onClick = { dismiss() }) })
}
