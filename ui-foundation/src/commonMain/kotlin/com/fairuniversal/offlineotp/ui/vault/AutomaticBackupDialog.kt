package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fairuniversal.offlineotp.ui.portable.PortableAutomaticBackupPolicy
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextField

/** Session-scoped credentials must never enter saveable state or portable preferences. */
@Composable
fun AutomaticBackupDialog(inputKey: Any, initialFolder: String, enabled: Boolean, busy: Boolean, status: String,
    onEnable: (String, String, String, Int, Int) -> Boolean, onDisable: () -> Unit, onRunNow: () -> Unit, onDismiss: () -> Unit,
    remembered: Boolean = false,
    initialMinutes: Int = PortableAutomaticBackupPolicy.DEFAULT_MINUTES,
    initialRetention: Int = PortableAutomaticBackupPolicy.DEFAULT_RETENTION,
    vaultCopyEnabled: Boolean = false,
    initialVaultCopy: Boolean = true,
    onEnableSnapshots: ((String, Int, Int) -> Boolean)? = null,
    strings: AutomaticBackupDialogStrings = AutomaticBackupDialogStrings(),
    onChooseFolder: (() -> Unit)? = null,
    disableEnabled: Boolean = true) {
    var folder by remember(inputKey, initialFolder) { mutableStateOf(initialFolder) }
    var password by remember(inputKey) { mutableStateOf("") }
    var confirmation by remember(inputKey) { mutableStateOf("") }
    var minutes by remember(inputKey, initialMinutes) { mutableStateOf(initialMinutes.toString()) }
    var keep by remember(inputKey, initialRetention) { mutableStateOf(initialRetention.toString()) }
    var useSnapshots by remember(inputKey, initialVaultCopy) { mutableStateOf(onEnableSnapshots != null && initialVaultCopy) }
    var invalid by remember(inputKey) { mutableStateOf(false) }
    fun clear() { password = ""; confirmation = "" }
    SharedDialogFrame(
        title = strings.title,
        onDismiss = { clear(); onDismiss() },
        confirmLabel = if (!enabled) strings.enableAndRemember else null,
        onConfirm = if (!enabled) {
            {
                val interval = minutes.toIntOrNull(); val retention = keep.toIntOrNull()
                if (useSnapshots && onEnableSnapshots != null) {
                    invalid = interval == null || retention == null || interval !in 1..1440 || retention !in 1..100
                    try {
                        if (!invalid) invalid = !onEnableSnapshots(folder, interval!!, retention!!)
                    } finally { clear() }
                } else {
                    invalid = interval == null || retention == null || !PortableAutomaticBackupPolicy.valid(
                        interval, retention, password.length, password == confirmation)
                    if (!invalid) {
                        try { invalid = !onEnable(folder, password, confirmation, interval!!, retention!!) }
                        finally { clear() }
                    }
                }
            }
        } else null,
        confirmEnabled = !busy,
        dismissLabel = strings.close,
        message = status,
        content = {
            ForestText(strings.policyNote)
            ForestText(strings.destinationNote)
            if (!enabled) {
                if (onChooseFolder == null) {
                    ForestTextField(enabled = !busy, value = folder, onValueChange = { if (it.length <= 4096) folder = it }, label = { ForestText(strings.folderField) })
                } else {
                    ForestText(strings.destinationLine(initialFolder))
                    ForestTextAction(strings.chooseDestination, enabled = !busy, onClick = { clear(); onChooseFolder() })
                }
                if (onEnableSnapshots != null) {
                    ForestTextAction(if (useSnapshots) strings.useSeparateExport else strings.useFullVaultCopies, enabled = !busy,
                        onClick = { clear(); invalid = false; useSnapshots = !useSnapshots })
                    if (useSnapshots) ForestText(strings.vaultCopyNote)
                }
                if (!useSnapshots) {
                    ForestTextField(enabled = !busy, value = password, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) password = it }, label = { ForestText(strings.passwordField) }, visualTransformation = PasswordVisualTransformation())
                    ForestTextField(enabled = !busy, value = confirmation, onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) confirmation = it }, label = { ForestText(strings.confirmPasswordField) }, visualTransformation = PasswordVisualTransformation())
                }
                ForestTextField(enabled = !busy, value = minutes, onValueChange = { if (it.length <= 4) minutes = it }, label = { ForestText(strings.intervalField) })
                ForestTextField(enabled = !busy, value = keep, onValueChange = { if (it.length <= 3) keep = it }, label = { ForestText(strings.retentionField) })
            }
            if (invalid) ForestText(strings.invalidMessage)
            if (enabled) {
                ForestText(strings.encryptionLine(
                    if (vaultCopyEnabled) strings.encryptionVaultCopy else strings.encryptionPassword
                ))
                ForestText(strings.destinationLine(initialFolder))
                ForestText(strings.intervalLine(initialMinutes, initialRetention))
                ForestTextAction(strings.backUpNow, enabled = !busy, onClick = onRunNow)
            }
            if (enabled || remembered) ForestTextAction(strings.disableAndForget, enabled = disableEnabled, onClick = { clear(); onDisable() })
        }
    )
}
