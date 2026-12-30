package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.vault.ForestText

@Composable
fun ArchiveExportDialog(labels: List<String>, onSelect: (Int) -> Unit, onDismiss: () -> Unit,
                        strings: ArchiveExportStrings = ArchiveExportWording.of()) {
    SharedDialogFrame(
        title = strings.title,
        onDismiss = onDismiss,
        // A chooser's one action is the way out, so it sits in the dismiss slot.
        dismissLabel = strings.cancel,
        content = {
            ForestText(text = strings.note)
            if (labels.isEmpty()) ForestText(text = strings.empty)
            labels.forEachIndexed { index, label -> ForestTextAction(text = strings.archiveLine(index + 1, label), onClick = { onSelect(index) }) }
        }
    )
}
