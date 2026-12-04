package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.Utilities.ThumbnailCatalog

/** Thin `:ui` adapter mapping [ThumbnailCatalog.NAMES] and [VaultArtwork] onto [SharedThumbnailPickerContent]. */
@Composable
internal fun ThumbnailPicker(
    selected: String?,
    artwork: VaultArtwork?,
    unchangedLabel: String,
    onSelect: (String?) -> Unit,
    onCancel: () -> Unit,
    strings: SharedThumbnailPickerStrings = SharedThumbnailPickerStrings()
) {
    SharedThumbnailPickerContent(
        selected = selected.orEmpty(),
        catalogNames = ThumbnailCatalog.NAMES,
        unchangedLabel = unchangedLabel,
        onSelect = { chosen -> onSelect(chosen.ifEmpty { null }) },
        onCancel = onCancel,
        artwork = artwork,
        strings = strings
    )
}

/** Thin `:ui` adapter mapping [ThumbnailCatalog.NAMES] and [VaultArtwork] onto [SharedThumbnailPickerDialog]. */
@Composable
fun ThumbnailPickerDialog(
    title: String,
    selected: String?,
    artwork: VaultArtwork?,
    unchangedLabel: String,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
    strings: SharedThumbnailPickerStrings = SharedThumbnailPickerStrings()
) {
    SharedThumbnailPickerDialog(
        title = title,
        selected = selected.orEmpty(),
        catalogNames = ThumbnailCatalog.NAMES,
        unchangedLabel = unchangedLabel,
        dismissLabel = strings.close,
        onSelect = { chosen -> onSelect(chosen.ifEmpty { null }) },
        onDismiss = onDismiss,
        artwork = artwork,
        strings = strings
    )
}
