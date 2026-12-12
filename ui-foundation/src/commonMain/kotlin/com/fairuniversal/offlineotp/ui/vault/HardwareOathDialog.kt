package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fairuniversal.offlineotp.ui.portable.HardwareInteractionPolicy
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
    SharedDialogFrame(
        title = strings.title,
        onDismiss = { pin = ""; onDismiss() },
        confirmLabel = strings.readRefresh,
        onConfirm = { submit(null) },
        confirmEnabled = !busy,
        dismissLabel = strings.close,
        message = message,
        content = {
            Text(text = strings.introNote)
            OutlinedTextField(value = pin, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) pin = it }, enabled = !busy,
                singleLine = true, label = { Text(text = strings.passwordField) }, visualTransformation = PasswordVisualTransformation())
            if (busy) Text(text = strings.waiting)
            labels.forEachIndexed { index, label ->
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
        }
    )
}

/** Same explicit, account-bound destructive confirmation on Android and desktop. */
@Composable
fun HardwareOathDeleteDialog(inputKey: Any, label: String, busy: Boolean = false,
                             strings: HardwareOathDialogStrings = HardwareOathDialogStrings(),
                             onConfirm: (CharArray) -> Unit, onDismiss: () -> Unit) {
    var accepting by remember(inputKey) { mutableStateOf(true) }
    var confirmation by remember(inputKey) { mutableStateOf("") }
    var pin by remember(inputKey) { mutableStateOf("") }
    fun dismiss() {
        accepting = false; pin = ""; confirmation = ""; onDismiss()
    }
    SharedDialogFrame(
        title = strings.deleteTitle,
        onDismiss = { dismiss() },
        confirmLabel = strings.deleteAction,
        onConfirm = {
            if (accepting && HardwareInteractionPolicy.canDelete(busy, confirmation)) {
                accepting = false
                val password = pin.toCharArray(); pin = ""; confirmation = ""; onConfirm(password)
            }
        },
        confirmEnabled = HardwareInteractionPolicy.canDelete(busy, confirmation),
        dismissLabel = strings.cancel,
        content = {
            Text(strings.deleteNote(label))
            OutlinedTextField(value = pin, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) pin = it },
                enabled = !busy, singleLine = true, label = { Text(strings.deletePasswordField) },
                visualTransformation = PasswordVisualTransformation())
            OutlinedTextField(value = confirmation, onValueChange = { if (it.length <= 6) confirmation = it },
                enabled = !busy, singleLine = true, label = { Text(strings.deleteConfirmField) })
        }
    )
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
    fun dismiss() {
        accepting = false; pin = ""; onDismiss()
    }
    SharedDialogFrame(
        title = strings.renameTitle,
        onDismiss = { dismiss() },
        confirmLabel = strings.renameAction,
        onConfirm = {
            if (accepting && HardwareInteractionPolicy.canRename(busy, true, name, confirmation)) {
                accepting = false
                val password = pin.toCharArray(); pin = ""; confirmation = ""; onConfirm(password, issuer, name)
            }
        },
        confirmEnabled = HardwareInteractionPolicy.canRename(busy, true, name, confirmation),
        dismissLabel = strings.cancel,
        content = {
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
        }
    )
}
