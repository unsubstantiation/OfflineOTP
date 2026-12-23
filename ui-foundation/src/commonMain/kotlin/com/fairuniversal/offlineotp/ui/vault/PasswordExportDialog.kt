package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

/** Only group counts/dialects, never columns or credential values, enter the chooser. */
@Composable
fun PasswordExportDialog(groups: List<String>, foreign: Int, archives: Int,
                         onSelect: (Int) -> Unit, onDismiss: () -> Unit,
                         strings: PasswordExportStrings = PasswordExportWording.of()) {
    SharedDialogFrame(
        title = strings.title,
        onDismiss = onDismiss,
        dismissLabel = strings.cancel,
        content = {
            Text(text = strings.note)
            Text(text = strings.excludedLine(foreign, archives))
            if (groups.isEmpty()) Text(text = strings.empty)
            groups.forEachIndexed { index, label -> ForestTextAction(text = label, onClick = { onSelect(index) }) }
        }
    )
}
