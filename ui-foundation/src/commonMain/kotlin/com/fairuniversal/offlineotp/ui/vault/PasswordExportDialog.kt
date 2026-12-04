package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Only group counts/dialects, never columns or credential values, enter the chooser. */
@Composable
fun PasswordExportDialog(groups: List<String>, foreign: Int, archives: Int,
                         onSelect: (Int) -> Unit, onDismiss: () -> Unit,
                         strings: PasswordExportStrings = PasswordExportStrings()) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(text = strings.title) },
        text = { Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            Text(text = strings.note)
            Text(text = strings.excludedLine(foreign, archives))
            if (groups.isEmpty()) Text(text = strings.empty)
            groups.forEachIndexed { index, label -> ForestTextAction(text = label, onClick = { onSelect(index) }) }
        } }, confirmButton = { ForestTextAction(text = strings.cancel, onClick = onDismiss) })
}
