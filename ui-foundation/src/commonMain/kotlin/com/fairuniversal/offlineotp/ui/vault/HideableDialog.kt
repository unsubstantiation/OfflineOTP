package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.theme.ForestType
import com.fairuniversal.offlineotp.ui.vault.ForestText

/**
 * Shared Compose notice dialog with a "don't show again" toggle.
 *
 * Host adapters resolve localized strings and persist the boolean preference.
 */
@Composable
fun HideableDialog(
    inputKey: Any,
    title: String,
    message: String,
    dontShowAgainLabel: String,
    confirmLabel: String,
    initialHidden: Boolean = false,
    onHiddenChanged: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var isHidden by remember(inputKey) { mutableStateOf(initialHidden) }

    fun finish() {
        onHiddenChanged(isHidden)
        onDismiss()
    }

    SharedDialogFrame(
        title = title,
        onDismiss = { finish() },
        confirmLabel = confirmLabel,
        onConfirm = { finish() },
        content = {
            ForestText(text = message, style = ForestType.body, color = ForestPalette.textSecondary)
            SharedToggleRow(
                label = dontShowAgainLabel,
                checked = isHidden,
                onCheckedChange = { next ->
                    isHidden = next
                    onHiddenChanged(next)
                }
            )
        }
    )
}
