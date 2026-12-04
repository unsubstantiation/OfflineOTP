package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun ArchiveExportDialog(labels: List<String>, onSelect: (Int) -> Unit, onDismiss: () -> Unit,
                        strings: ArchiveExportStrings = ArchiveExportStrings()) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(text = strings.title) },
        text = { Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            Text(text = strings.note)
            if (labels.isEmpty()) Text(text = strings.empty)
            labels.forEachIndexed { index, label -> ForestTextAction(text = strings.archiveLine(index + 1, label), onClick = { onSelect(index) }) }
        } }, confirmButton = { ForestTextAction(text = strings.cancel, onClick = onDismiss) })
}
