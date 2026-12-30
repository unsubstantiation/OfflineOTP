package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.ui.vault.ForestText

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
            ForestText(text = strings.currentDirectoryLabel)
            ForestText(text = directory)
            ForestText(text = strings.filenamesLabel)
            filenames.forEach { ForestText(text = it) }
            (guidance ?: strings.guidance).forEach { ForestText(text = it) }
        }
    )
}
