package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** One merge/replace disclosure for password-encrypted and native-picker restore flows. */
@Composable
fun RestoreModeSelection(replace: Boolean, busy: Boolean,
                         strings: BackupDialogStrings = BackupDialogStrings(),
                         onReplaceChange: (Boolean) -> Unit) {
    Text(text = strings.mergeDisclosure)
    ForestTextAction(text = if (!replace) strings.mergeSelected else strings.merge, enabled = !busy,
        onClick = { if (!busy) onReplaceChange(false) })
    ForestTextAction(text = if (replace) strings.replaceSelected else strings.replaceAllCurrent, enabled = !busy,
        onClick = { if (!busy) onReplaceChange(true) })
    if (replace) Text(text = strings.replaceWarning)
}

/** Android asks before the picker; Compose hosts with decoded previews embed the selection above. */
@Composable
fun RestoreModeDialog(inputKey: Any, onConfirm: (Boolean) -> Unit, onDismiss: () -> Unit,
                      strings: BackupDialogStrings = BackupDialogStrings()) {
    var replace by remember(inputKey) { mutableStateOf(false) }
    SharedDialogFrame(
        title = strings.modeTitle,
        onDismiss = onDismiss,
        confirmLabel = if (replace) strings.chooseToReplace else strings.chooseToMerge,
        onConfirm = { onConfirm(replace) },
        dismissLabel = strings.cancel,
        content = {
            Text(text = strings.modeBody)
            RestoreModeSelection(replace = replace, busy = false, strings = strings, onReplaceChange = { replace = it })
        }
    )
}
