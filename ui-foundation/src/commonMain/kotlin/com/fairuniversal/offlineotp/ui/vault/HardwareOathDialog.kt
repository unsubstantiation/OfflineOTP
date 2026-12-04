package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds

@Composable
fun HardwareOathDialog(
    inputKey: Any,
    labels: List<String>,
    codes: List<String?>,
    counters: List<Boolean>,
    busy: Boolean,
    message: String?,
    onSubmit: (CharArray, Int?) -> Unit,
    onDismiss: () -> Unit,
    onCopyCode: ((Int) -> Unit)? = null,
    onDelete: ((CharArray, Int) -> Unit)? = null,
    onRename: ((CharArray, Int, String, String) -> Unit)? = null,
    strings: HardwareOathDialogStrings = HardwareOathDialogStrings()
) {
    var renaming by remember(inputKey, labels) { mutableStateOf<Int?>(null) }
    var deleting by remember(inputKey, labels) { mutableStateOf<Int?>(null) }
    var pin by remember(inputKey) { mutableStateOf("") }
    fun submit(index: Int?) { val value = pin.toCharArray(); pin = ""; onSubmit(value, index) }
    val selected = deleting
    if (selected != null && onDelete != null) {
        HardwareOathDeleteDialog(inputKey = inputKey to selected, label = labels.getOrNull(selected).orEmpty(),
            busy = busy, strings = strings,
            onConfirm = { password -> deleting = null; onDelete(password, selected) },
            onDismiss = { deleting = null; pin = "" })
        return
    }
    val renameIndex = renaming
    if (renameIndex != null && onRename != null) {
        HardwareOathRenameDialog(inputKey = inputKey to renameIndex, label = labels.getOrNull(renameIndex).orEmpty(), busy = busy,
            strings = strings,
            onConfirm = { password, issuer, name -> renaming = null; onRename(password, renameIndex, issuer, name) },
            onDismiss = { renaming = null; pin = "" })
        return
    }
    AlertDialog(onDismissRequest = { pin = ""; onDismiss() }, title = { Text(text = strings.title) },
        text = { Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            Text(text = strings.introNote)
            OutlinedTextField(value = pin, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) pin = it }, enabled = !busy,
                singleLine = true, label = { Text(text = strings.passwordField) }, visualTransformation = PasswordVisualTransformation())
            if (busy) Text(text = strings.waiting)
            if (message != null) Text(text = message)
            if (deleting == null) labels.forEachIndexed { index, label ->
                val currentCode = codes.getOrNull(index)
                Text(text = label)
                Text(text = currentCode ?: strings.hiddenOrExpired)
                if (currentCode != null && onCopyCode != null) {
                    ForestTextAction(text = strings.copyCode, enabled = !busy, onClick = { onCopyCode(index) })
                }
                ForestTextAction(text = if (counters.getOrNull(index) == true) strings.advanceHotp else strings.calculate,
                    enabled = !busy, onClick = { submit(index) })
                if (onRename != null) ForestTextAction(strings.renameAccount, enabled = !busy, onClick = { renaming = index; pin = "" })
                if (onDelete != null) ForestTextAction(strings.deleteAccount, enabled = !busy, onClick = { deleting = index; pin = "" })
            }
        } }, confirmButton = { ForestTextAction(text = strings.readRefresh, enabled = !busy && deleting == null, onClick = { submit(null) }) },
        dismissButton = { ForestTextAction(text = strings.close, onClick = { pin = ""; onDismiss() }) })
}

/** Same explicit, account-bound destructive confirmation on Android and desktop. */
@Composable
fun HardwareOathDeleteDialog(inputKey: Any, label: String, busy: Boolean = false,
                             strings: HardwareOathDialogStrings = HardwareOathDialogStrings(),
                             onConfirm: (CharArray) -> Unit, onDismiss: () -> Unit) {
    var accepting by remember(inputKey) { mutableStateOf(true) }
    var confirmation by remember(inputKey) { mutableStateOf("") }
    var pin by remember(inputKey) { mutableStateOf("") }
    AlertDialog(onDismissRequest = { accepting = false; pin = ""; confirmation = ""; onDismiss() },
        title = { Text(strings.deleteTitle) },
        text = { Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            Text(strings.deleteNote(label))
            OutlinedTextField(value = pin, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) pin = it },
                enabled = !busy, singleLine = true, label = { Text(strings.deletePasswordField) },
                visualTransformation = PasswordVisualTransformation())
            OutlinedTextField(value = confirmation, onValueChange = { if (it.length <= 6) confirmation = it },
                enabled = !busy, singleLine = true, label = { Text(strings.deleteConfirmField) })
        } }, confirmButton = {
            ForestTextAction(strings.deleteAction, enabled = !busy && confirmation == "DELETE", onClick = {
                if (accepting && !busy && confirmation == "DELETE") {
                    accepting = false
                    val password = pin.toCharArray(); pin = ""; confirmation = ""; onConfirm(password)
                }
            })
        }, dismissButton = { ForestTextAction(strings.cancel, onClick = { accepting = false; pin = ""; confirmation = ""; onDismiss() }) })
}


@Composable
fun HardwareOathRenameDialog(inputKey: Any, label: String, busy: Boolean = false,
                             strings: HardwareOathDialogStrings = HardwareOathDialogStrings(),
                             onConfirm: (CharArray, String, String) -> Unit, onDismiss: () -> Unit) {
    var accepting by remember(inputKey) { mutableStateOf(true) }
    var issuer by remember(inputKey) { mutableStateOf("") }
    var name by remember(inputKey) { mutableStateOf("") }
    var confirmation by remember(inputKey) { mutableStateOf("") }
    var pin by remember(inputKey) { mutableStateOf("") }
    AlertDialog(onDismissRequest = { accepting = false; pin = ""; onDismiss() }, title = { Text(strings.renameTitle) },
        text = { Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            Text(strings.renameNote(label))
            OutlinedTextField(value = issuer, onValueChange = { if (it.length <= 64) issuer = it }, enabled = !busy,
                singleLine = true, label = { Text(strings.newIssuerField) })
            OutlinedTextField(value = name, onValueChange = { if (it.length <= 64) name = it }, enabled = !busy,
                singleLine = true, label = { Text(strings.newNameField) })
            OutlinedTextField(value = pin, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) pin = it },
                enabled = !busy, singleLine = true, label = { Text(strings.renamePasswordField) },
                visualTransformation = PasswordVisualTransformation())
            OutlinedTextField(value = confirmation, onValueChange = { if (it.length <= 6) confirmation = it }, enabled = !busy,
                singleLine = true, label = { Text(strings.renameConfirmField) })
        } }, confirmButton = {
            ForestTextAction(strings.renameAction, enabled = !busy && name.isNotEmpty() && confirmation == "RENAME", onClick = {
                if (accepting && !busy && name.isNotEmpty() && confirmation == "RENAME") {
                    accepting = false
                    val password = pin.toCharArray(); pin = ""; confirmation = ""; onConfirm(password, issuer, name)
                }
            })
        }, dismissButton = { ForestTextAction(strings.cancel, onClick = { accepting = false; pin = ""; onDismiss() }) })
}
