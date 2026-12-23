package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import com.fairuniversal.offlineotp.domain.ThumbnailCatalog

/** Thin `:ui` adapter mapping [ThumbnailCatalog.names] and [VaultArtwork] onto [SharedThumbnailPickerDialog]. */
@Composable
fun ThumbnailPickerDialog(
    title: String,
    selected: String?,
    artwork: VaultArtwork?,
    unchangedLabel: String,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
    strings: SharedThumbnailPickerStrings = SharedThumbnailPickerWording.of()
) {
    EntryActionSurfaceContent(EntryActionSurface.Artwork(
        title = title,
        selected = selected.orEmpty(),
        catalogNames = ThumbnailCatalog.names,
        unchangedLabel = unchangedLabel,
        dismissLabel = strings.close,
        onSelect = { chosen -> onSelect(chosen.ifEmpty { null }) },
        onDismiss = onDismiss,
        artwork = artwork,
        strings = strings
    ))
}
