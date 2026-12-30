package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.theme.ForestType
import com.fairuniversal.offlineotp.ui.vault.ForestText

/**
 * Shared modal busy/status dialog across Android, Desktop and iOS (for example while re-encrypting
 * the vault or waiting for a USB/NFC security key).
 *
 * When [onCancel] is null, dismissal gestures are ignored so background re-encryption cannot be
 * abandoned mid-flight; when [onCancel] is provided, cancelling notifies the host once.
 */
@Composable
fun BusyProgressDialog(
    title: String,
    message: String,
    cancelLabel: String? = null,
    onCancel: (() -> Unit)? = null
) {
    SharedDialogFrame(
        title = title,
        // There is no action to dismiss with while the work owns the vault: the host decides when
        // the dialog may close.
        onDismiss = { onCancel?.invoke() },
        dismissLabel = if (cancelLabel != null && onCancel != null) cancelLabel else null,
        content = { ForestText(text = message, style = ForestType.body, color = ForestPalette.textSecondary) }
    )
}
