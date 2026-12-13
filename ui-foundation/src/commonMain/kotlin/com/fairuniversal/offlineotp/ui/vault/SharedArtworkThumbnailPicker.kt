package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable

/**
 * The catalog leg of every shared secret form's artwork chooser. Owns the identical tail those
 * forms used to carry: rendering [SharedThumbnailPickerDialog] with the blank-means-keep rule in
 * one place. The caller keeps the `pickingThumbnail` state and the `input.copy(thumbnail = …)`
 * update.
 *
 * @param initial the artwork identifier to keep when a blank selection arrives with
 *   [keepOnBlank] set (the entry's current artwork, or empty for a new draft whose
 *   "automatic" resolution stays empty).
 * @param keepOnBlank true when a blank selection keeps [initial] — right for an edit form; false
 *   when a blank selection means "automatic", right for a new-entry form.
 */
@Composable
fun SharedArtworkThumbnailPicker(
    visible: Boolean,
    selected: String,
    catalogNames: List<String>,
    unchangedLabel: String,
    artwork: VaultArtwork?,
    initial: String,
    keepOnBlank: Boolean,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    if (!visible) return
    EntryActionSurfaceContent(EntryActionSurface.Artwork(
        selected = selected,
        catalogNames = catalogNames,
        unchangedLabel = unchangedLabel,
        artwork = artwork,
        onSelect = { chosen ->
            onSelect(if (keepOnBlank) chosen.ifEmpty { initial } else chosen)
        },
        onDismiss = onDismiss
    ))
}
