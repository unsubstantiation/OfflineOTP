package com.fairuniversal.offlineotp.ui.vault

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
fun EncryptedRestoreDialog(inputKey: Any, busy: Boolean, count: Int?, failed: Boolean,
                           onDecode: (String) -> Unit, onConfirm: (Boolean) -> Unit, onDismiss: () -> Unit,
                           onDecodeSelected: ((String, String, String) -> Unit)? = null,
                           errorText: String? = null,
                           decodeDescription: String? = null,
                           strings: BackupDialogStrings = BackupDialogStrings()) {
    var password by remember(inputKey) { mutableStateOf("") }
    var format by remember(inputKey) { mutableStateOf("vault-copy") }
    var variant by remember(inputKey) { mutableStateOf("encrypted") }
    var replace by remember(inputKey, count) { mutableStateOf(false) }
    fun dismiss() { password = ""; onDismiss() }
    AlertDialog(onDismissRequest = { dismiss() }, title = { Text(text = strings.restoreTitle) },
        text = { ScrollableDialogBody {
            if (count == null) {
                if (onDecodeSelected != null) FullBackupFormatSelection(format, variant, busy, strings) { selected, encoding ->
                    format = selected; variant = encoding; password = ""
                }
                Text(text = decodeDescription ?: if (onDecodeSelected != null) strings.decodeSelectedDescription else strings.decodeDescription)
                Text(if (format == "vault-copy") strings.vaultCopyPasswordHint else strings.exportPasswordHint)
                if (!(onDecodeSelected != null && format == "andotp" && variant == "plain")) OutlinedTextField(value = password,
                    onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) password = it },
                    enabled = !busy, singleLine = true, label = { Text(text = strings.backupPasswordField) },
                    visualTransformation = PasswordVisualTransformation())
            } else {
                Text(text = strings.entryCount(count))
                RestoreModeSelection(replace = replace, busy = busy, strings = strings, onReplaceChange = { replace = it })
            }
            if (busy) Text(text = strings.decrypting)
            if (failed) SharedStatusMessage(errorText ?: strings.restoreFailure)
        } },
        confirmButton = { ForestTextAction(text = if (count == null) strings.openBackup else if (replace) strings.replaceAllEntries else strings.mergeEntries,
            enabled = !busy && (count != null || password.isNotEmpty() || onDecodeSelected != null && format == "andotp" && variant == "plain"), onClick = {
                if (count != null) onConfirm(replace)
                else { val text = password; password = ""; if (onDecodeSelected != null) onDecodeSelected(text, format, variant) else onDecode(text) }
            }) },
        dismissButton = { ForestTextAction(text = strings.cancel, onClick = { dismiss() }) })
}

/**
 * Stable wire identifiers shared with native codecs. Two source families, no trial decryption.
 *
 * `vault-copy` means a backup this app made: the saved vault container or the `OOTP` Argon2id export,
 * told apart by magic bytes before any password is used. The legacy PBKDF2 `OOTP` export that older
 * OfflineOTP versions wrote is not a source any more — it reads only as the andOTP 0.6.3+ backup whose
 * wire format it shares.
 */
@Composable
fun FullBackupFormatSelection(format: String, variant: String, busy: Boolean,
                              strings: BackupDialogStrings = BackupDialogStrings(),
                              onSelect: (String, String) -> Unit) {
    Text(strings.sourceFormatTitle)
    listOf("vault-copy" to strings.formatCurrent,
        "andotp" to strings.formatAndOtp).forEach { (id, title) ->
        ForestTextAction(if (format == id) strings.selected(title) else title, enabled = !busy, onClick = { onSelect(id, "encrypted") })
    }
    if (format == "andotp") {
        Text(strings.andOtpEncodingTitle)
        listOf("encrypted" to strings.encodingEncrypted, "plain" to strings.encodingPlain,
            "pre063" to strings.encodingPre063).forEach { (id, title) ->
            ForestTextAction(if (variant == id) strings.selected(title) else title, enabled = !busy, onClick = { onSelect(format, id) })
        }
        if (variant == "pre063") Text(strings.pre063Warning)
        if (variant == "plain") Text(strings.plainWarning)
    }
}
