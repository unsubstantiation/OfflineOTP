package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextField

/**
 * Masked, bounded mOTP entry PIN input shared across Android, desktop and native hosts.
 *
 * Note: this is per-entry mOTP (Mobile-OTP) secret material, never a vault-unlock PIN. Input is
 * not saveable, resets when [inputKey] changes, and clears the UI state reference before
 * submission or dismissal. The host validates the live entry and session before persisting.
 */
@Composable
fun SharedEntryPinDialog(
    entryId: Long,
    title: String,
    inputLabel: String,
    confirmLabel: String,
    dismissLabel: String,
    maxLength: Int,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
    initialValue: String = "",
    error: String? = null,
    inputKey: Any = entryId,
    busy: Boolean = false,
    strings: SharedProgressStrings = SharedProgressWording.of()
) {
    var pin by remember(inputKey) { mutableStateOf(initialValue.take(maxLength)) }
    fun dismiss() { pin = ""; onDismiss() }
    SharedDialogFrame(
        title = title,
        onDismiss = { dismiss() },
        confirmLabel = confirmLabel,
        onConfirm = {
            val submitted = pin
            pin = ""
            onSubmit(submitted)
        },
        confirmEnabled = !busy && pin.isNotEmpty(),
        dismissLabel = dismissLabel,
        message = error,
        content = {
            ForestTextField(
                value = pin,
                enabled = !busy,
                onValueChange = { if (it.length <= maxLength) pin = it },
                label = { ForestText(text = inputLabel) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                visualTransformation = PasswordVisualTransformation()
            )
            if (busy) ForestText(text = strings.saving)
        }
    )
}
