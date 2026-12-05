package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.portable.PortablePasswordImportMode

/**
 * Shared browser/password-file import dialog across Android, Desktop and iOS.
 *
 * Host owns file bytes and preview/install lifecycle; Compose holds only the selected import mode.
 */
@Composable
fun SharedPasswordImportDialog(
    inputKey: Any,
    busy: Boolean,
    count: Int?,
    failed: Boolean,
    onRead: (PortablePasswordImportMode) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    strings: SharedPasswordImportStrings = SharedPasswordImportStrings()
) {
    var mode by remember(inputKey) { mutableStateOf(PortablePasswordImportMode.INDIVIDUAL) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = strings.title) },
        text = { ScrollableDialogBody {
            Text(text = strings.note)
            if (count == null && !busy) {
                ForestTextAction(
                    text = if (mode == PortablePasswordImportMode.INDIVIDUAL) strings.individualSelected else strings.individual,
                    onClick = { mode = PortablePasswordImportMode.INDIVIDUAL }
                )
                ForestTextAction(
                    text = if (mode == PortablePasswordImportMode.ARCHIVE) strings.archiveSelected else strings.archive,
                    onClick = { mode = PortablePasswordImportMode.ARCHIVE }
                )
                Text(text = strings.modesNote)
            }
            if (busy) Text(text = strings.reading)
            if (count != null) Text(text = strings.readyLine(count))
            if (failed) SharedStatusMessage(strings.failure)
        } },
        confirmButton = {
            ForestTextAction(
                text = if (count == null) strings.readAction else strings.importAction,
                enabled = !busy,
                onClick = { if (count == null) onRead(mode) else onConfirm() }
            )
        },
        dismissButton = { ForestTextAction(text = strings.cancel, onClick = onDismiss) }
    )
}
