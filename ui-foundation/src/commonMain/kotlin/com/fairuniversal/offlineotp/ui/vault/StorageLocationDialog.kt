package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Plain text only: paths are not URLs, markup, shell commands or automatic clipboard payloads. */
@Composable
fun StorageLocationDialog(
    directory: String,
    filenames: List<String>,
    onDismiss: () -> Unit,
    title: String? = null,
    guidance: List<String>? = null,
    strings: StorageLocationStrings = StorageLocationStrings()
) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(text = title ?: strings.title) },
        text = { Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            Text(text = strings.currentDirectoryLabel)
            Text(text = directory)
            Text(text = strings.filenamesLabel)
            filenames.forEach { Text(text = it) }
            (guidance ?: strings.guidance).forEach { Text(text = it) }
        } }, confirmButton = { ForestTextAction(text = strings.close, onClick = onDismiss) })
}
