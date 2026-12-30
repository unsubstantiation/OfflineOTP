package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.vault.ForestText

/**
 * Shared read-only entry detail dialog. Nothing is stored in saved state; dismissing or
 * detaching the host drops the rendered lines with the composition.
 */
@Composable
fun EntryDetailsDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    actions: List<String> = emptyList(),
    onAction: ((Int) -> Unit)? = null
) {
    SharedDialogFrame(
        title = title,
        onDismiss = onDismiss,
        confirmLabel = confirmLabel,
        onConfirm = onDismiss,
        content = {
            if (body.isNotEmpty()) {
                ForestText(text = body)
            }
            if (onAction != null) {
                actions.forEachIndexed { index, label ->
                    ForestTextAction(text = label, onClick = { onAction(index) })
                }
            }
        }
    )
}
