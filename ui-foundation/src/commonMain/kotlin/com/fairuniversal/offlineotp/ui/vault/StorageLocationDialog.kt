package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

/** Plain text only: paths are not URLs, markup, shell commands or automatic clipboard payloads. */
@Composable
fun StorageLocationDialog(
    directory: String,
    filenames: List<String>,
    onDismiss: () -> Unit,
    title: String? = null,
    guidance: List<String>? = null,
    strings: StorageLocationStrings = StorageLocationWording.of()
) {
    SharedDialogFrame(
        title = title ?: strings.title,
        onDismiss = onDismiss,
        confirmLabel = strings.close,
        onConfirm = onDismiss,
        content = {
            Text(text = strings.currentDirectoryLabel)
            Text(text = directory)
            Text(text = strings.filenamesLabel)
            filenames.forEach { Text(text = it) }
            (guidance ?: strings.guidance).forEach { Text(text = it) }
        }
    )
}
