package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun ArchiveExportDialog(labels: List<String>, onSelect: (Int) -> Unit, onDismiss: () -> Unit,
                        strings: ArchiveExportStrings = ArchiveExportWording.of()) {
    SharedDialogFrame(
        title = strings.title,
        onDismiss = onDismiss,
        // A chooser's one action is the way out, so it sits in the dismiss slot.
        dismissLabel = strings.cancel,
        content = {
            Text(text = strings.note)
            if (labels.isEmpty()) Text(text = strings.empty)
            labels.forEachIndexed { index, label -> ForestTextAction(text = strings.archiveLine(index + 1, label), onClick = { onSelect(index) }) }
        }
    )
}
