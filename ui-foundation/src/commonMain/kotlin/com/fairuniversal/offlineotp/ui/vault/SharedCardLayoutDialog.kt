package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fairuniversal.offlineotp.ui.portable.PortableCardDisplaySelection
import com.fairuniversal.offlineotp.ui.portable.PortableCardLayout
import com.fairuniversal.offlineotp.ui.portable.PortableLabelDisplay
import com.fairuniversal.offlineotp.ui.portable.PortableTapMode

/** Shared Compose vault card layout and display selector across Desktop and iOS. */
@Composable
fun SharedCardLayoutDialog(
    inputKey: Any,
    current: PortableCardLayout,
    failed: Boolean,
    onSave: (PortableCardLayout) -> Unit,
    onDismiss: () -> Unit,
    hideIssuer: Boolean? = null,
    onSaveAppearance: ((PortableCardLayout, Boolean) -> Unit)? = null,
    showPreviousToken: Boolean? = null,
    tokenGroupSize: Int? = null,
    allowDefaultGrouping: Boolean = true,
    onSaveDisplay: ((PortableCardLayout, Boolean, Boolean, Int?) -> Unit)? = null,
    showIndividualCountdowns: Boolean? = null,
    onSaveCardDisplay: ((PortableCardLayout, Boolean, Boolean, Int?, Boolean) -> Unit)? = null,
    labelDisplay: PortableLabelDisplay? = null,
    showThumbnails: Boolean? = null,
    onSaveFullDisplay: ((PortableCardLayout, Boolean, Boolean, Int?, Boolean, PortableLabelDisplay, Boolean) -> Unit)? = null,
    labelSizeSp: Int? = null,
    highlightExpiringTokens: Boolean? = null,
    tapSingle: PortableTapMode? = null,
    tapDouble: PortableTapMode? = null,
    onSaveCompleteDisplay: ((
        PortableCardLayout,
        Boolean,
        Boolean,
        Int?,
        Boolean,
        PortableLabelDisplay,
        Boolean,
        Int,
        Boolean,
        PortableTapMode,
        PortableTapMode
    ) -> Unit)? = null,
    hideGlobalTimeout: Boolean? = null,
    tapToRevealTimeoutSeconds: Int? = null,
    thumbnailSizeDp: Int? = null,
    focusSearchOnStart: Boolean? = null,
    minimizeOnCopy: Boolean? = null,
    onSaveSelection: ((PortableCardDisplaySelection) -> Unit)? = null,
    busy: Boolean = false,
    error: String? = null
) {
    var selected by remember(inputKey) { mutableStateOf(current) }
    var hideIssuerChecked by remember(inputKey) { mutableStateOf(hideIssuer == true) }
    var showPreviousChecked by remember(inputKey) { mutableStateOf(showPreviousToken != false) }
    var selectedGroupSize by remember(inputKey) { mutableStateOf(tokenGroupSize) }
    var showIndividualChecked by remember(inputKey) { mutableStateOf(showIndividualCountdowns != false) }
    var selectedLabelDisplay by remember(inputKey) { mutableStateOf(labelDisplay ?: PortableLabelDisplay.TRUNCATE) }
    var showThumbnailsChecked by remember(inputKey) { mutableStateOf(showThumbnails != false) }
    var selectedLabelSizeSp by remember(inputKey) {
        mutableStateOf(PortableTapMode.normalizeLabelSizeSp(labelSizeSp ?: 0))
    }
    var highlightExpiringChecked by remember(inputKey) { mutableStateOf(highlightExpiringTokens != false) }
    var selectedTapSingle by remember(inputKey) { mutableStateOf(tapSingle ?: PortableTapMode.REVEAL) }
    var selectedTapDouble by remember(inputKey) { mutableStateOf(tapDouble ?: PortableTapMode.NOTHING) }
    var hideGlobalTimeoutChecked by remember(inputKey) { mutableStateOf(hideGlobalTimeout == true) }
    var selectedRevealTimeoutSeconds by remember(inputKey) {
        mutableStateOf(PortableTapMode.normalizeRevealTimeoutSeconds(tapToRevealTimeoutSeconds ?: 0))
    }
    var selectedThumbnailSizeDp by remember(inputKey) {
        mutableStateOf(PortableCardLayout.normalizeThumbnailSizeDp(thumbnailSizeDp ?: 0))
    }
    var focusSearchChecked by remember(inputKey) { mutableStateOf(focusSearchOnStart == true) }
    var minimizeOnCopyChecked by remember(inputKey) { mutableStateOf(minimizeOnCopy == true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Card layout") },
        text = {
            ScrollableDialogBody {
                Text(text = "Choose the Compose vault card layout. Saving keeps your current filter and revealed entries.")
                for (layout in PortableCardLayout.values()) {
                    val label = when (layout) {
                        PortableCardLayout.DEFAULT -> "Default"
                        PortableCardLayout.COMPACT -> "Compact"
                        PortableCardLayout.FULL -> "Full"
                    }
                    ForestTextAction(
                        text = if (selected == layout) "Selected: $label" else label,
                        onClick = { selected = layout }
                    )
                }
                if (labelDisplay != null) {
                    Text(
                        text = "Label display",
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    for (mode in PortableLabelDisplay.values()) {
                        val label = when (mode) {
                            PortableLabelDisplay.TRUNCATE -> "Truncate"
                            PortableLabelDisplay.SCROLL -> "Scroll"
                            PortableLabelDisplay.MULTILINE -> "Multiline"
                        }
                        ForestTextAction(
                            text = if (selectedLabelDisplay == mode) "Selected: $label" else label,
                            onClick = { selectedLabelDisplay = mode }
                        )
                    }
                }
                if (labelSizeSp != null) {
                    Text(
                        text = "Label size",
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    val sizeOptions = buildList {
                        addAll(PortableTapMode.LABEL_SIZE_OPTIONS)
                        if (selectedLabelSizeSp !in PortableTapMode.LABEL_SIZE_OPTIONS) {
                            add(selectedLabelSizeSp)
                        }
                    }.sorted()
                    for (size in sizeOptions) {
                        val label = if (size <= 0) "Default" else "$size sp"
                        ForestTextAction(
                            text = if (selectedLabelSizeSp == size) "Selected: $label" else label,
                            onClick = { selectedLabelSizeSp = size }
                        )
                    }
                }
                if (onSaveDisplay != null || onSaveCardDisplay != null || onSaveFullDisplay != null || onSaveCompleteDisplay != null || onSaveSelection != null) {
                    Text(
                        text = "Token grouping",
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    val groupOptions = buildList<Pair<Int?, String>> {
                        if (allowDefaultGrouping) add(null to "Default")
                        add(0 to "Don't split")
                        add(2 to "After two characters")
                        add(3 to "After three characters")
                    }
                    for ((size, label) in groupOptions) {
                        ForestTextAction(
                            text = if (selectedGroupSize == size) "Selected: $label" else label,
                            onClick = { selectedGroupSize = size }
                        )
                    }
                }
                if (tapSingle != null) {
                    Text(
                        text = "Single tap on card",
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    for (mode in PortableTapMode.values()) {
                        val label = when (mode) {
                            PortableTapMode.NOTHING -> "Nothing"
                            PortableTapMode.REVEAL -> "Reveal or hide"
                            PortableTapMode.COPY -> "Copy token"
                        }
                        ForestTextAction(
                            text = if (selectedTapSingle == mode) "Selected: $label" else label,
                            onClick = { selectedTapSingle = mode }
                        )
                    }
                }
                if (tapDouble != null) {
                    Text(
                        text = "Double tap on card",
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    for (mode in PortableTapMode.values()) {
                        val label = when (mode) {
                            PortableTapMode.NOTHING -> "Nothing"
                            PortableTapMode.REVEAL -> "Reveal or hide"
                            PortableTapMode.COPY -> "Copy token"
                        }
                        ForestTextAction(
                            text = if (selectedTapDouble == mode) "Selected: $label" else label,
                            onClick = { selectedTapDouble = mode }
                        )
                    }
                }
                if (tapToRevealTimeoutSeconds != null) {
                    Text(
                        text = "Auto-hide revealed codes",
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    val timeoutOptions = buildList {
                        addAll(PortableTapMode.REVEAL_TIMEOUT_OPTIONS)
                        if (selectedRevealTimeoutSeconds !in PortableTapMode.REVEAL_TIMEOUT_OPTIONS) {
                            add(selectedRevealTimeoutSeconds)
                        }
                    }.sorted()
                    for (seconds in timeoutOptions) {
                        val label = PortableTapMode.revealTimeoutLabel(seconds)
                        ForestTextAction(
                            text = if (selectedRevealTimeoutSeconds == seconds) "Selected: $label" else label,
                            onClick = { selectedRevealTimeoutSeconds = seconds }
                        )
                    }
                }
                if (hideIssuer != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { hideIssuerChecked = !hideIssuerChecked }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = hideIssuerChecked,
                            onCheckedChange = { hideIssuerChecked = it }
                        )
                        Text(text = "Hide issuer label on cards")
                    }
                }
                if (showPreviousToken != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showPreviousChecked = !showPreviousChecked }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = showPreviousChecked,
                            onCheckedChange = { showPreviousChecked = it }
                        )
                        Text(text = "Show previous code when revealed")
                    }
                }
                if (showIndividualCountdowns != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showIndividualChecked = !showIndividualChecked }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = showIndividualChecked,
                            onCheckedChange = { showIndividualChecked = it }
                        )
                        Text(text = "Show individual countdown timers")
                    }
                }
                if (showThumbnails != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showThumbnailsChecked = !showThumbnailsChecked }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = showThumbnailsChecked,
                            onCheckedChange = { showThumbnailsChecked = it }
                        )
                        Text(text = "Show entry thumbnails")
                    }
                }
                if (thumbnailSizeDp != null && showThumbnailsChecked) {
                    Text(
                        text = "Thumbnail size",
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    val thumbSizeOptions = buildList {
                        addAll(PortableCardLayout.THUMBNAIL_SIZE_OPTIONS)
                        if (selectedThumbnailSizeDp !in PortableCardLayout.THUMBNAIL_SIZE_OPTIONS) {
                            add(selectedThumbnailSizeDp)
                        }
                    }.sorted()
                    for (dpValue in thumbSizeOptions) {
                        val label = PortableCardLayout.thumbnailSizeLabel(dpValue)
                        ForestTextAction(
                            text = if (selectedThumbnailSizeDp == dpValue) "Selected: $label" else label,
                            onClick = { selectedThumbnailSizeDp = dpValue }
                        )
                    }
                }
                if (highlightExpiringTokens != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { highlightExpiringChecked = !highlightExpiringChecked }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = highlightExpiringChecked,
                            onCheckedChange = { highlightExpiringChecked = it }
                        )
                        Text(text = "Highlight expiring codes")
                    }
                }
                if (hideGlobalTimeout != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { hideGlobalTimeoutChecked = !hideGlobalTimeoutChecked }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = hideGlobalTimeoutChecked,
                            onCheckedChange = { hideGlobalTimeoutChecked = it }
                        )
                        Text(text = "Hide global timeout bar")
                    }
                }
                if (focusSearchOnStart != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { focusSearchChecked = !focusSearchChecked }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = focusSearchChecked,
                            onCheckedChange = { focusSearchChecked = it }
                        )
                        Text(text = "Focus search on unlock")
                    }
                }
                if (minimizeOnCopy != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { minimizeOnCopyChecked = !minimizeOnCopyChecked }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = minimizeOnCopyChecked,
                            onCheckedChange = { minimizeOnCopyChecked = it }
                        )
                        Text(text = "Minimize window after copying")
                    }
                }
                if (failed) SharedStatusMessage(error ?: "Could not save the layout. The current layout has not changed.")
                if (busy) Text(text = "Saving…")
            }
        },
        confirmButton = {
            ForestTextAction(text = "Save", enabled = !busy, onClick = {
                when {
                    onSaveSelection != null -> onSaveSelection(
                        PortableCardDisplaySelection(
                            layout = selected,
                            hideIssuer = hideIssuerChecked,
                            showPreviousToken = showPreviousChecked,
                            tokenGroupSize = selectedGroupSize,
                            showIndividualCountdowns = showIndividualChecked,
                            labelDisplay = selectedLabelDisplay,
                            showThumbnails = showThumbnailsChecked,
                            labelSizeSp = selectedLabelSizeSp,
                            highlightExpiringTokens = highlightExpiringChecked,
                            tapSingle = selectedTapSingle,
                            tapDouble = selectedTapDouble,
                            hideGlobalTimeout = hideGlobalTimeoutChecked,
                            tapToRevealTimeoutSeconds = selectedRevealTimeoutSeconds,
                            thumbnailSizeDp = selectedThumbnailSizeDp,
                            focusSearchOnStart = focusSearchChecked,
                            minimizeOnCopy = minimizeOnCopyChecked
                        )
                    )
                    onSaveCompleteDisplay != null -> onSaveCompleteDisplay(
                        selected,
                        hideIssuerChecked,
                        showPreviousChecked,
                        selectedGroupSize,
                        showIndividualChecked,
                        selectedLabelDisplay,
                        showThumbnailsChecked,
                        selectedLabelSizeSp,
                        highlightExpiringChecked,
                        selectedTapSingle,
                        selectedTapDouble
                    )
                    onSaveFullDisplay != null -> onSaveFullDisplay(
                        selected,
                        hideIssuerChecked,
                        showPreviousChecked,
                        selectedGroupSize,
                        showIndividualChecked,
                        selectedLabelDisplay,
                        showThumbnailsChecked
                    )
                    onSaveCardDisplay != null -> onSaveCardDisplay(
                        selected,
                        hideIssuerChecked,
                        showPreviousChecked,
                        selectedGroupSize,
                        showIndividualChecked
                    )
                    onSaveDisplay != null -> onSaveDisplay(selected, hideIssuerChecked, showPreviousChecked, selectedGroupSize)
                    onSaveAppearance != null && hideIssuer != null -> onSaveAppearance(selected, hideIssuerChecked)
                    else -> onSave(selected)
                }
            })
        },
        dismissButton = { ForestTextAction(text = "Cancel", onClick = onDismiss) }
    )
}
