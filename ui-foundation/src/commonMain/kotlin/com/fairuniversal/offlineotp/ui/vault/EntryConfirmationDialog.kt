package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.vault.ForestText

/**
 * Shared entry-action confirmation chrome. The host owns the pending action and validates its
 * stable entry id against the live session on confirmation. No entry, key or secret is retained
 * here; removing the pending action from composition dismisses the dialog (including on lock).
 * All wording comes from the caller so Android can use its localized resources.
 */
@Composable
fun EntryConfirmationDialog(
    title: String,
    message: String,
    confirmLabel: String,
    dismissLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    error: String? = null,
    busy: Boolean = false,
    strings: SharedProgressStrings = SharedProgressWording.of()
) {
    SharedDialogFrame(
        title = title,
        onDismiss = onDismiss,
        dismissLabel = dismissLabel,
        confirmLabel = confirmLabel,
        onConfirm = onConfirm,
        confirmEnabled = !busy,
        message = error,
        content = {
            ForestText(text = message)
            if (busy) ForestText(text = strings.working)
        }
    )
}

/** Shared two-button confirmation dialog with an explicit boolean option toggle. */
@Composable
fun CheckboxConfirmationDialog(
    inputKey: Any,
    title: String,
    message: String,
    checkboxLabel: String,
    confirmLabel: String,
    dismissLabel: String,
    onConfirm: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    initialChecked: Boolean = false
) {
    var checked by remember(inputKey) { mutableStateOf(initialChecked) }
    SharedDialogFrame(
        title = title,
        onDismiss = onDismiss,
        dismissLabel = dismissLabel,
        confirmLabel = confirmLabel,
        onConfirm = { onConfirm(checked) },
        content = {
            ForestText(text = message)
            SharedToggleRow(label = checkboxLabel, checked = checked, onCheckedChange = { checked = it })
        }
    )
}
