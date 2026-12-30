package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fairuniversal.offlineotp.ui.portable.HardwareInteractionPolicy
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextField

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
    strings: HardwareOathDialogStrings = HardwareOathDialogWording.of(),
    transportControls: HardwareOathTransportControls? = null
) {
    var renaming by remember(inputKey, labels) { mutableStateOf<Int?>(null) }
    var deleting by remember(inputKey, labels) { mutableStateOf<Int?>(null) }
    var pin by remember(inputKey) { mutableStateOf("") }
    var counterConsent by remember(inputKey) { mutableStateOf(false) }
    fun submit(index: Int?) {
        if (busy || (index != null && index !in labels.indices)) return
        if (transportControls != null && index != null && !transportControls.canCalculate(index, counterConsent)) return
        val value = pin.toCharArray(); val consent = counterConsent
        pin = ""; counterConsent = false
        if (transportControls != null && index != null) transportControls.calculate(index, value, consent)
        else if (transportControls == null) onSubmit(value, index)
        else value.fill('\u0000')
    }
    val selected = deleting
    if (selected != null && onDelete != null) {
        HardwareAccountConfirmationSurfaceContent(HardwareAccountConfirmationSurface.Delete(inputKey = inputKey to selected, label = labels.getOrNull(selected).orEmpty(),
            busy = busy, strings = strings,
            onConfirm = { password -> deleting = null; onDelete(password, selected) },
            onDismiss = { deleting = null; pin = "" }))
        return
    }
    val renameIndex = renaming
    if (renameIndex != null && onRename != null) {
        HardwareAccountConfirmationSurfaceContent(HardwareAccountConfirmationSurface.Rename(inputKey = inputKey to renameIndex, label = labels.getOrNull(renameIndex).orEmpty(), busy = busy,
            strings = strings,
            onConfirm = { password, issuer, name -> renaming = null; onRename(password, renameIndex, issuer, name) },
            onDismiss = { renaming = null; pin = "" }))
        return
    }
    SharedDialogFrame(
        title = strings.title,
        onDismiss = { pin = ""; counterConsent = false; onDismiss() },
        confirmLabel = if (transportControls == null) strings.readRefresh else null,
        onConfirm = { submit(null) },
        confirmEnabled = !busy,
        dismissLabel = strings.close,
        message = message,
        content = {
            ForestText(text = strings.introNote)
            ForestTextField(value = pin, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) pin = it }, enabled = !busy,
                singleLine = true, label = { ForestText(text = strings.passwordField) }, visualTransformation = PasswordVisualTransformation())
            if (busy && strings.waiting.isNotEmpty()) ForestText(text = strings.waiting)
            if (transportControls != null) {
                SharedToggleRow(label = transportControls.counterConsentLabel, checked = counterConsent,
                    enabled = !busy, onCheckedChange = { if (!busy) counterConsent = it })
                transportControls.reads.forEach { action ->
                    ForestTextAction(text = action.label, enabled = !busy && action.enabled, onClick = {
                        if (!busy && action.enabled) {
                            val value = pin.toCharArray(); val consent = counterConsent
                            pin = ""; counterConsent = false
                            transportControls.read(action.id, value, consent)
                        }
                    })
                }
            }
            labels.forEachIndexed { index, label ->
                val currentCode = codes.getOrNull(index)
                ForestText(text = label)
                if (transportControls == null) ForestText(text = currentCode ?: strings.hiddenOrExpired)
                if (currentCode != null && onCopyCode != null) {
                    ForestTextAction(text = strings.copyCode, enabled = !busy, onClick = { onCopyCode(index) })
                }
                val account = transportControls?.accounts?.getOrNull(index)
                ForestTextAction(text = account?.calculateLabel ?: if (counters.getOrNull(index) == true) strings.advanceHotp else strings.calculate,
                    enabled = !busy && (transportControls?.canCalculate(index, counterConsent) ?: true), onClick = { submit(index) })
                if (account != null) {
                    if (account.calculateDetail.isNotEmpty()) ForestText(account.calculateDetail)
                    ForestTextAction(account.renameLabel, enabled = !busy && account.canRename, onClick = {
                        if (!busy && account.canRename) { pin = ""; counterConsent = false; transportControls?.selectRename(index) }
                    })
                    if (account.renameDetail.isNotEmpty()) ForestText(account.renameDetail)
                    ForestTextAction(account.deleteLabel, enabled = !busy && account.canDelete, onClick = {
                        if (!busy && account.canDelete) { pin = ""; counterConsent = false; transportControls?.selectDelete(index) }
                    })
                } else {
                    if (onRename != null) ForestTextAction(strings.renameAccount, enabled = !busy, onClick = { if (!busy) { renaming = index; pin = "" } })
                    if (onDelete != null) ForestTextAction(strings.deleteAccount, enabled = !busy, onClick = { if (!busy) { deleting = index; pin = "" } })
                }
            }
            if (transportControls != null && !transportControls.code.isNullOrEmpty()) {
                if (transportControls.codeLabel.isNotEmpty()) ForestText(transportControls.codeLabel)
                ForestText(transportControls.code)
                ForestTextAction(transportControls.copyLabel, enabled = !busy && transportControls.copyEnabled,
                    onClick = { transportControls.copy() })
            }
        }
    )
}

/** Same explicit, account-bound destructive confirmation on Android and desktop. */
@Composable
fun HardwareOathDeleteDialog(inputKey: Any, label: String, busy: Boolean = false,
                             strings: HardwareOathDialogStrings = HardwareOathDialogWording.of(),
                             onConfirm: (CharArray) -> Unit, onDismiss: () -> Unit, errorText: String? = null) {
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
        message = errorText,
        content = {
            ForestText(strings.deleteNote(label))
            ForestTextField(value = pin, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) pin = it },
                enabled = !busy, singleLine = true, label = { ForestText(strings.deletePasswordField) },
                visualTransformation = PasswordVisualTransformation())
            ForestTextField(value = confirmation, onValueChange = { if (it.length <= 6) confirmation = it },
                enabled = !busy, singleLine = true, label = { ForestText(strings.deleteConfirmField) })
        }
    )
}


@Composable
fun HardwareOathRenameDialog(inputKey: Any, label: String, busy: Boolean = false,
                             strings: HardwareOathDialogStrings = HardwareOathDialogWording.of(),
                             onConfirm: (CharArray, String, String) -> Unit, onDismiss: () -> Unit, errorText: String? = null) {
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
        message = errorText,
        content = {
            ForestText(strings.renameNote(label))
            ForestTextField(value = issuer, onValueChange = { if (it.length <= 64) issuer = it }, enabled = !busy,
                singleLine = true, label = { ForestText(strings.newIssuerField) })
            ForestTextField(value = name, onValueChange = { if (it.length <= 64) name = it }, enabled = !busy,
                singleLine = true, label = { ForestText(strings.newNameField) })
            ForestTextField(value = pin, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) pin = it },
                enabled = !busy, singleLine = true, label = { ForestText(strings.renamePasswordField) },
                visualTransformation = PasswordVisualTransformation())
            ForestTextField(value = confirmation, onValueChange = { if (it.length <= 6) confirmation = it }, enabled = !busy,
                singleLine = true, label = { ForestText(strings.renameConfirmField) })
        }
    )
}
