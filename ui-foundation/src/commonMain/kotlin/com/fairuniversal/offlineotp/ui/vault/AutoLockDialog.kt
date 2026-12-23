package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Host-supplied timeout and background-relock options; opening/dismissing never changes a setting. */
@Composable
fun AutoLockDialog(
    inputKey: Any,
    currentSeconds: Int,
    options: List<Int>,
    failed: Boolean,
    onSave: (Int) -> Unit,
    onDismiss: () -> Unit,
    relockOnBackground: Boolean? = null,
    relockOnBackgroundLabel: String? = null,
    onSaveWithBackground: ((Int, Boolean) -> Unit)? = null,
    strings: AutoLockStrings = AutoLockWording.of(),
    busy: Boolean = false,
    error: String? = null
) {
    var selected by remember(inputKey) { mutableStateOf(currentSeconds) }
    var relockChecked by remember(inputKey) { mutableStateOf(relockOnBackground == true) }
    SharedDialogFrame(
        title = strings.title,
        onDismiss = onDismiss,
        dismissLabel = strings.cancel,
        confirmLabel = strings.save,
        confirmEnabled = !busy,
        onConfirm = {
            if (onSaveWithBackground != null) {
                onSaveWithBackground(selected, relockChecked)
            } else {
                onSave(selected)
            }
        },
        message = error ?: if (failed) strings.saveFailed else null,
        content = {
            Text(text = strings.note)
            for (seconds in (options + currentSeconds).distinct()) {
                val label = strings.durationLabel(seconds)
                ForestTextAction(
                    text = if (seconds == selected) strings.selectedOption(label) else label,
                    onClick = { if (!busy) selected = seconds }
                )
            }
            if (relockOnBackground != null) {
                SharedToggleRow(
                    label = relockOnBackgroundLabel ?: strings.relockOnBackground,
                    checked = relockChecked,
                    onCheckedChange = { if (!busy) relockChecked = it }
                )
            }
        }
    )
}
