package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.vault.ForestText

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
            ForestText(text = strings.note)
            ForestText(text = strings.excludedLine(foreign, archives))
            if (groups.isEmpty()) ForestText(text = strings.empty)
            groups.forEachIndexed { index, label -> ForestTextAction(text = label, onClick = { onSelect(index) }) }
        }
    )
}
