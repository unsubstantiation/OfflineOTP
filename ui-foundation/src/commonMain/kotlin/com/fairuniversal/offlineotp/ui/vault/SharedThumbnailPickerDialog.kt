package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextField

/** Locale-independent filtering shared by the live picker and its executable contract checks. */
fun filterThumbnailNames(catalogNames: List<String>, query: String): List<String> {
    val trimmed = query.trim()
    return if (trimmed.isEmpty()) catalogNames else catalogNames.filter { it.contains(trimmed, ignoreCase = true) }
}

/**
 * Shared searchable brand-logo / thumbnail picker body across Android, Desktop and iOS.
 *
 * Host adapters pass their platform [catalogNames] and an optional [iconContent] renderer so
 * `:ui-foundation` remains free of `:jvm-adapters` and platform bitmap toolkits. Passing `""` to [onSelect]
 * restores automatic issuer resolution (create) or keeps/resets the default mark.
 */
@Composable
fun SharedThumbnailPickerContent(
    selected: String = "",
    catalogNames: List<String>,
    unchangedLabel: String? = null,
    onSelect: (String) -> Unit,
    onCancel: (() -> Unit)? = null,
    artwork: VaultArtwork? = null,
    enabled: Boolean = true,
    iconContent: (@Composable (String) -> Unit)? = null,
    strings: SharedThumbnailPickerStrings = SharedThumbnailPickerWording.of()
) {
    var query by remember { mutableStateOf("") }
    val trimmed = query.trim()
    val filtered = remember(catalogNames, trimmed) {
        filterThumbnailNames(catalogNames, trimmed)
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ForestTextField(
            value = query,
            enabled = enabled,
            onValueChange = { if (it.length <= PortableInputBounds.MAX_SHORT_TEXT_CHARS) query = it },
            singleLine = true,
            label = { ForestText(text = strings.searchField) },
            modifier = Modifier.fillMaxWidth()
        )
        ForestTextAction(text = unchangedLabel ?: strings.automatic, enabled = enabled, onClick = { onSelect("") })
        ForestText(text = strings.defaultNote)
        if (filtered.isEmpty()) {
            ForestText(text = strings.noMatch)
        }
        // Explicit height avoids nesting an unbounded scrollable inside AlertDialog content.
        LazyColumn(modifier = Modifier.height(240.dp)) {
            items(filtered, key = { it }) { name ->
                val hover = rememberForestHover()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .forestHover(hover, enabled = enabled)
                        .clickable(enabled = enabled) { onSelect(name) }
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (iconContent != null) {
                        iconContent(name)
                    } else {
                        SharedCatalogArtworkIcon(name = name, artwork = artwork)
                    }
                    ForestText(
                        text = if (name == selected) strings.selectedName(name) else name,
                        color = if (name == selected) ForestPalette.accent else ForestPalette.textPrimary
                    )
                }
            }
        }
        onCancel?.let { cancel ->
            ForestTextAction(text = strings.backAction, onClick = cancel)
        }
    }
}

/** Standalone dialog wrapper around [SharedThumbnailPickerContent] across Android, Desktop and iOS. */
@Composable
fun SharedThumbnailPickerDialog(
    title: String? = null,
    selected: String = "",
    catalogNames: List<String>,
    unchangedLabel: String? = null,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String? = null,
    artwork: VaultArtwork? = null,
    busy: Boolean = false,
    message: String = "",
    iconContent: (@Composable (String) -> Unit)? = null,
    strings: SharedThumbnailPickerStrings = SharedThumbnailPickerWording.of()
) {
    SharedDialogFrame(
        title = title ?: strings.title,
        onDismiss = onDismiss,
        confirmLabel = dismissLabel ?: strings.close,
        onConfirm = onDismiss,
        message = message.ifEmpty { null },
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (busy) ForestText(text = strings.saving)
                SharedThumbnailPickerContent(
                    selected = selected,
                    catalogNames = catalogNames,
                    unchangedLabel = unchangedLabel,
                    onSelect = onSelect,
                    artwork = artwork,
                    enabled = !busy,
                    iconContent = iconContent,
                    strings = strings
                )
            }
        }
    )
}
