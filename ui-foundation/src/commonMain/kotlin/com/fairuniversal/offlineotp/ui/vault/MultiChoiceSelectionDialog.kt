package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.theme.ForestType
import com.fairuniversal.offlineotp.ui.vault.ForestText

/**
 * Shared multi-choice checklist dialog for account/record export selection.
 *
 * Only display labels enter this form; secret payloads remain owned by the host until confirmation.
 */
@Composable
fun MultiChoiceSelectionDialog(
    inputKey: Any,
    title: String,
    message: String,
    items: List<String>,
    confirmLabel: String,
    dismissLabel: String,
    onConfirm: (Set<Int>) -> Unit,
    onDismiss: () -> Unit,
    initialSelected: Set<Int> = emptySet(),
    allowEmpty: Boolean = false,
    busy: Boolean = false,
    error: String? = null,
    strings: SharedProgressStrings = SharedProgressWording.of(),
    fixed: Map<Int, String> = emptyMap()
) {
    var selected by remember(inputKey) {
        mutableStateOf(initialSelected.filter { it in items.indices }.toSet())
    }
    SharedDialogFrame(
        title = title,
        onDismiss = onDismiss,
        confirmLabel = confirmLabel,
        onConfirm = { onConfirm(selected) },
        confirmEnabled = !busy && (allowEmpty || selected.isNotEmpty()),
        dismissLabel = dismissLabel,
        message = error,
        content = {
            if (message.isNotEmpty()) {
                ForestText(text = message, style = ForestType.body, color = ForestPalette.textSecondary)
                Spacer(Modifier.height(4.dp))
            }
            if (busy) ForestText(text = strings.saving)
            items.forEachIndexed { index, label ->
                val checked = index in selected
                val toggle = {
                    selected = if (checked) selected - index else selected + index
                }
                val reason = fixed[index]
                SharedToggleRow(label = label, checked = checked, enabled = !busy && reason == null,
                    onCheckedChange = { toggle() })
                if (reason != null) ForestText(text = reason, style = ForestType.label, color = ForestPalette.textSecondary)
            }
        }
    )
}

/** Shared single-choice preference form. Opening or dismissing never commits a value. */
@Composable
fun SingleChoiceSelectionDialog(
    inputKey: Any,
    title: String,
    items: List<String>,
    initialSelected: Int,
    confirmLabel: String,
    dismissLabel: String,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
    message: String = "",
    enabledIndices: Set<Int>? = null,
    busy: Boolean = false,
    error: String? = null
) {
    var selected by remember(inputKey) { mutableStateOf(initialSelected) }
    fun selectable() = selected in items.indices && (enabledIndices == null || selected in enabledIndices)
    SharedDialogFrame(
        title = title,
        onDismiss = onDismiss,
        confirmLabel = confirmLabel,
        onConfirm = { if (!busy && selectable()) onConfirm(selected) },
        confirmEnabled = !busy && selectable(),
        message = error,
        dismissLabel = dismissLabel,
        content = {
            if (message.isNotEmpty()) ForestText(text = message)
            items.forEachIndexed { index, label ->
                ForestTextAction(text = if (index == selected) "Selected: $label" else label,
                    enabled = !busy && (enabledIndices == null || index in enabledIndices),
                    onClick = { if (!busy) selected = index })
            }
        }
    )
}
