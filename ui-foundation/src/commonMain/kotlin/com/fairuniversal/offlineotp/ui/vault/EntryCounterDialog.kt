package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextField

/**
 * Shared HOTP counter editor. Validation stays host-supplied ([isValid]) so the dialog never
 * offers a value the entry model rejects.
 */
@Composable
fun EntryCounterDialog(
    inputKey: Any,
    initialCounter: String,
    title: String,
    inputLabel: String,
    confirmLabel: String,
    dismissLabel: String,
    isValid: (String) -> Boolean,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
    busy: Boolean = false,
    error: String? = null,
    strings: SharedProgressStrings = SharedProgressWording.of(),
    clearOnSubmit: Boolean = true
) {
    var value by remember(inputKey) { mutableStateOf(initialCounter) }
    fun dismiss() { value = ""; onDismiss() }
    val valid = isValid(value)
    SharedDialogFrame(
        title = title,
        onDismiss = { dismiss() },
        confirmLabel = confirmLabel,
        onConfirm = {
            val submitted = value
            if (clearOnSubmit) value = ""
            onSubmit(submitted)
        },
        confirmEnabled = !busy && valid,
        dismissLabel = dismissLabel,
        message = error,
        content = {
            ForestTextField(
                value = value,
                enabled = !busy,
                onValueChange = { if (it.length <= 20) value = it },
                label = { ForestText(text = inputLabel) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            if (busy) ForestText(text = strings.saving)
        }
    )
}
