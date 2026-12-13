package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.Utilities.ThumbnailCatalog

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
    EntryActionSurfaceContent(EntryActionSurface.Artwork(
        title = title,
        selected = selected.orEmpty(),
        catalogNames = ThumbnailCatalog.NAMES,
        unchangedLabel = unchangedLabel,
        dismissLabel = strings.close,
        onSelect = { chosen -> onSelect(chosen.ifEmpty { null }) },
        onDismiss = onDismiss,
        artwork = artwork,
        strings = strings
    ))
}
