package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds

/** Shared biometric-enrolment password confirmation. The host verifies/stores the vault key. */
@Composable
fun BiometricEnableDialog(
    title: String,
    detail: String,
    passwordLabel: String,
    confirmLabel: String,
    cancelLabel: String,
    initialError: String?,
    onConfirm: (String) -> String?,
    onDismiss: () -> Unit,
    busy: Boolean = false,
    operationError: String? = null,
    inputKey: Any = Unit
) {
    var password by remember(inputKey) { mutableStateOf("") }
    var error by remember(inputKey) { mutableStateOf(initialError) }
    fun dismiss() { password = ""; onDismiss() }
    SharedDialogFrame(
        title = title,
        onDismiss = { dismiss() },
        dismissLabel = cancelLabel,
        confirmLabel = confirmLabel,
        onConfirm = {
            if (!busy && password.isNotEmpty() && password.length <= PortableInputBounds.MAX_TEXT_CHARS) {
                val submitted = password
                password = ""
                error = onConfirm(submitted)
            }
        },
        confirmEnabled = !busy && password.isNotEmpty(),
        message = operationError ?: error,
        content = {
            Text(detail, modifier = Modifier.padding(bottom = 12.dp))
            OutlinedTextField(
                value = password,
                enabled = !busy,
                onValueChange = {
                    if (it.length <= PortableInputBounds.MAX_TEXT_CHARS) {
                        password = it
                        error = null
                    }
                },
                label = { Text(passwordLabel) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
        }
    )
}
