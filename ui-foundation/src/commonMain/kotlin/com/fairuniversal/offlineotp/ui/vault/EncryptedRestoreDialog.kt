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
    var replace by remember(inputKey, count) { mutableStateOf(false) }
    fun dismiss() { password = ""; onDismiss() }
    AlertDialog(onDismissRequest = { dismiss() }, title = { Text(text = strings.restoreTitle) },
        text = { ScrollableDialogBody {
            if (count == null) {
                if (onDecodeSelected != null) FullBackupFormatSelection(format, busy, strings) { selected ->
                    format = selected; password = ""
                }
                Text(text = decodeDescription ?: if (onDecodeSelected != null) strings.decodeSelectedDescription else strings.decodeDescription)
                Text(if (format == "vault-copy") strings.vaultCopyPasswordHint else strings.exportPasswordHint)
                // Every source this app can read is encrypted, so the password is always required.
                OutlinedTextField(value = password,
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
            enabled = !busy && (count != null || password.isNotEmpty()), onClick = {
                if (count != null) onConfirm(replace)
                else { val text = password; password = ""; if (onDecodeSelected != null) onDecodeSelected(text, format, ENCRYPTED_ANDOTP) else onDecode(text) }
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
 *
 * The andOTP family has exactly one supported encoding: the 0.6.3+ encrypted backup. The unencrypted
 * and pre-0.6.3 encodings are unsupported, so they are not offered — an option a user can pick is a
 * promise the app keeps, and these two were never kept.
 */
@Composable
fun FullBackupFormatSelection(format: String, busy: Boolean,
                              strings: BackupDialogStrings = BackupDialogStrings(),
                              onSelect: (String) -> Unit) {
    Text(strings.sourceFormatTitle)
    listOf("vault-copy" to strings.formatCurrent,
        "andotp" to strings.formatAndOtp).forEach { (id, title) ->
        ForestTextAction(if (format == id) strings.selected(title) else title, enabled = !busy, onClick = { onSelect(id) })
    }
}

/**
 * The only andOTP encoding this app reads: the 0.6.3+ encrypted backup.
 *
 * The host's decode callback still takes a variant because the codec names it on the wire; there is
 * nothing left to choose, so every selection carries this one.
 */
const val ENCRYPTED_ANDOTP = "encrypted"
