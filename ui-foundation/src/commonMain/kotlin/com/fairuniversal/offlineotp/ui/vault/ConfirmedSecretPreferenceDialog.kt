package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

/** Shared preference shell. The input slot hosts common fields with platform protection policy. */
@Composable
fun ConfirmedSecretPreferenceDialog(title: String, description: String, confirmLabel: String, dismissLabel: String,
                                   valid: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit,
                                   credentialInput: @Composable () -> Unit) {
    SharedDialogFrame(
        title = title,
        onDismiss = onDismiss,
        confirmLabel = confirmLabel,
        onConfirm = onConfirm,
        confirmEnabled = valid,
        dismissLabel = dismissLabel,
        content = {
            Text(description)
            credentialInput()
        }
    )
}
