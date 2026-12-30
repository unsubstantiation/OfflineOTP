package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.theme.ForestType
import com.fairuniversal.offlineotp.ui.vault.ForestText

/** Only field names enter the chooser, never their secret values. */
@Composable
fun EntryCopyDialog(
    fields: List<String>,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
    title: String? = null,
    cancelLabel: String? = null,
    message: String? = null,
    strings: EntryCopyStrings = EntryCopyStrings(),
    busy: Boolean = false,
    enabledIndices: Set<Int>? = null
) {
    SharedDialogFrame(
        title = title ?: strings.title,
        onDismiss = onDismiss,
        // The only action a chooser has is the way out, so it sits in the dismiss slot.
        dismissLabel = cancelLabel ?: strings.cancel,
        content = {
            if (!message.isNullOrEmpty()) {
                ForestText(text = message, style = ForestType.body, color = ForestPalette.textSecondary)
                Spacer(Modifier.height(4.dp))
            }
            fields.forEachIndexed { index, field ->
                val enabled = !busy && (enabledIndices == null || index in enabledIndices)
                ForestTextAction(text = field, enabled = enabled, onClick = { if (enabled) onSelect(index) })
            }
        }
    )
}
