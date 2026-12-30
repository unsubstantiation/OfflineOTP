package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.portable.PortablePasswordImportMode
import com.fairuniversal.offlineotp.ui.vault.ForestText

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
    strings: SharedPasswordImportStrings = SharedPasswordImportWording.of()
) {
    var mode by remember(inputKey) { mutableStateOf(PortablePasswordImportMode.INDIVIDUAL) }
    SharedDialogFrame(
        title = strings.title,
        onDismiss = onDismiss,
        confirmLabel = if (count == null) strings.readAction else strings.importAction,
        onConfirm = { if (count == null) onRead(mode) else onConfirm() },
        confirmEnabled = !busy,
        dismissLabel = strings.cancel,
        message = if (failed) strings.failure else null,
        content = {
            ForestText(text = strings.note)
            if (count == null && !busy) {
                ForestTextAction(
                    text = if (mode == PortablePasswordImportMode.INDIVIDUAL) strings.individualSelected else strings.individual,
                    onClick = { mode = PortablePasswordImportMode.INDIVIDUAL }
                )
                ForestTextAction(
                    text = if (mode == PortablePasswordImportMode.ARCHIVE) strings.archiveSelected else strings.archive,
                    onClick = { mode = PortablePasswordImportMode.ARCHIVE }
                )
                ForestText(text = strings.modesNote)
            }
            if (busy) ForestText(text = strings.reading)
            if (count != null) ForestText(text = strings.readyLine(count))
        }
    )
}
