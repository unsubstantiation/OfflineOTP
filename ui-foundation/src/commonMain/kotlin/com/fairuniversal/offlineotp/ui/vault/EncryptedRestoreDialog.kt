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
fun EncryptedRestoreDialog(inputKey: Any, busy: Boolean, count: Int?, failed: Boolean,
                           onDecode: (String) -> Unit, onConfirm: (Boolean) -> Unit, onDismiss: () -> Unit,
                           onDecodeSelected: ((String, String) -> Unit)? = null,
                           errorText: String? = null,
                           decodeDescription: String? = null,
                           strings: BackupDialogStrings = BackupDialogWording.of()) {
    var password by remember(inputKey) { mutableStateOf("") }
    var format by remember(inputKey) { mutableStateOf("auto") }
    var replace by remember(inputKey, count) { mutableStateOf(false) }
    fun dismiss() { password = ""; onDismiss() }
    SharedDialogFrame(
        title = strings.restoreTitle,
        onDismiss = { dismiss() },
        confirmLabel = if (count == null) strings.openBackup else if (replace) strings.replaceAllEntries else strings.mergeEntries,
        onConfirm = {
            if (count != null) onConfirm(replace)
            else { val text = password; password = ""; if (onDecodeSelected != null) onDecodeSelected(text, format) else onDecode(text) }
        },
        confirmEnabled = !busy && (count != null || password.isNotEmpty()),
        dismissLabel = strings.cancel,
        message = if (failed) errorText ?: strings.restoreFailure else null,
        content = {
            if (count == null) {
                if (onDecodeSelected != null) FullBackupFormatSelection(format, busy, strings) { selected ->
                    format = selected; password = ""
                }
                ForestText(text = decodeDescription ?: if (onDecodeSelected != null) strings.decodeSelectedDescription else strings.decodeDescription)
                ForestText(if (format == "vault-copy") strings.vaultCopyPasswordHint else strings.exportPasswordHint)
                // Every source this app can read is encrypted, so the password is always required.
                ForestTextField(value = password,
                    onValueChange = { if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) password = it },
                    enabled = !busy, singleLine = true, label = { ForestText(text = strings.backupPasswordField) },
                    visualTransformation = PasswordVisualTransformation())
            } else {
                ForestText(text = strings.entryCount(count))
                RestoreModeSelection(replace = replace, busy = busy, strings = strings, onReplaceChange = { replace = it })
            }
            if (busy) ForestText(text = strings.decrypting)
        }
    )
}

/**
 * Stable wire identifiers shared with native codecs. Two source families, no trial decryption.
 *
 * `vault-copy` means a backup this app made: the saved vault container or the `OOTP` Argon2id export,
 * told apart by magic bytes before any password is used.
 *
 * The andOTP family has exactly one supported shape: the 0.6.3+ encrypted backup. The unencrypted and
 * pre-0.6.3 files are not supported anywhere in this app, so they are not offered and the picker has
 * no encoding list — an option a user can pick is a promise the app keeps, and those two were never kept.
 */
@Composable
fun FullBackupFormatSelection(format: String, busy: Boolean,
                              strings: BackupDialogStrings = BackupDialogWording.of(),
                              onSelect: (String) -> Unit) {
    ForestText(strings.sourceFormatTitle)
    listOf("auto" to strings.formatAuto,
        "vault-copy" to strings.formatCurrent,
        "andotp" to strings.formatAndOtp).forEach { (id, title) ->
        ForestTextAction(if (format == id) strings.selected(title) else title, enabled = !busy, onClick = { onSelect(id) })
    }
}


