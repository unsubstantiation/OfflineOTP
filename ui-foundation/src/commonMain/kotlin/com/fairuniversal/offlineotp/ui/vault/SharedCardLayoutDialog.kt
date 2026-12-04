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
    error: String? = null,
    strings: SharedCardLayoutStrings = SharedCardLayoutStrings()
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
        title = { Text(text = strings.title) },
        text = {
            ScrollableDialogBody {
                Text(text = strings.note)
                for (layout in PortableCardLayout.values()) {
                    val label = when (layout) {
                        PortableCardLayout.DEFAULT -> strings.defaultOption
                        PortableCardLayout.COMPACT -> strings.compact
                        PortableCardLayout.FULL -> strings.full
                    }
                    ForestTextAction(
                        text = if (selected == layout) strings.selected(label) else label,
                        onClick = { selected = layout }
                    )
                }
                if (labelDisplay != null) {
                    Text(
                        text = strings.labelDisplay,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    for (mode in PortableLabelDisplay.values()) {
                        val label = when (mode) {
                            PortableLabelDisplay.TRUNCATE -> strings.truncate
                            PortableLabelDisplay.SCROLL -> strings.scroll
                            PortableLabelDisplay.MULTILINE -> strings.multiline
                        }
                        ForestTextAction(
                            text = if (selectedLabelDisplay == mode) strings.selected(label) else label,
                            onClick = { selectedLabelDisplay = mode }
                        )
                    }
                }
                if (labelSizeSp != null) {
                    Text(
                        text = strings.labelSize,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    val sizeOptions = buildList {
                        addAll(PortableTapMode.LABEL_SIZE_OPTIONS)
                        if (selectedLabelSizeSp !in PortableTapMode.LABEL_SIZE_OPTIONS) {
                            add(selectedLabelSizeSp)
                        }
                    }.sorted()
                    for (size in sizeOptions) {
                        val label = if (size <= 0) strings.defaultOption else strings.sp(size)
                        ForestTextAction(
                            text = if (selectedLabelSizeSp == size) strings.selected(label) else label,
                            onClick = { selectedLabelSizeSp = size }
                        )
                    }
                }
                if (onSaveDisplay != null || onSaveCardDisplay != null || onSaveFullDisplay != null || onSaveCompleteDisplay != null || onSaveSelection != null) {
                    Text(
                        text = strings.tokenGrouping,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    val groupOptions = buildList<Pair<Int?, String>> {
                        if (allowDefaultGrouping) add(null to strings.defaultOption)
                        add(0 to strings.dontSplit)
                        add(2 to strings.afterTwo)
                        add(3 to strings.afterThree)
                    }
                    for ((size, label) in groupOptions) {
                        ForestTextAction(
                            text = if (selectedGroupSize == size) strings.selected(label) else label,
                            onClick = { selectedGroupSize = size }
                        )
                    }
                }
                if (tapSingle != null) {
                    Text(
                        text = strings.singleTap,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    for (mode in PortableTapMode.values()) {
                        val label = when (mode) {
                            PortableTapMode.NOTHING -> strings.nothing
                            PortableTapMode.REVEAL -> strings.revealOrHide
                            PortableTapMode.COPY -> strings.copyToken
                        }
                        ForestTextAction(
                            text = if (selectedTapSingle == mode) strings.selected(label) else label,
                            onClick = { selectedTapSingle = mode }
                        )
                    }
                }
                if (tapDouble != null) {
                    Text(
                        text = strings.doubleTap,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    for (mode in PortableTapMode.values()) {
                        val label = when (mode) {
                            PortableTapMode.NOTHING -> strings.nothing
                            PortableTapMode.REVEAL -> strings.revealOrHide
                            PortableTapMode.COPY -> strings.copyToken
                        }
                        ForestTextAction(
                            text = if (selectedTapDouble == mode) strings.selected(label) else label,
                            onClick = { selectedTapDouble = mode }
                        )
                    }
                }
                if (tapToRevealTimeoutSeconds != null) {
                    Text(
                        text = strings.autoHide,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    val timeoutOptions = buildList {
                        addAll(PortableTapMode.REVEAL_TIMEOUT_OPTIONS)
                        if (selectedRevealTimeoutSeconds !in PortableTapMode.REVEAL_TIMEOUT_OPTIONS) {
                            add(selectedRevealTimeoutSeconds)
                        }
                    }.sorted()
                    for (seconds in timeoutOptions) {
                        val label = if (seconds <= 0) strings.stayVisible else strings.seconds(seconds)
                        ForestTextAction(
                            text = if (selectedRevealTimeoutSeconds == seconds) strings.selected(label) else label,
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
                        Text(text = strings.hideIssuer)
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
                        Text(text = strings.showPrevious)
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
                        Text(text = strings.individualCountdowns)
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
                        Text(text = strings.showThumbnails)
                    }
                }
                if (thumbnailSizeDp != null && showThumbnailsChecked) {
                    Text(
                        text = strings.thumbnailSize,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    val thumbSizeOptions = buildList {
                        addAll(PortableCardLayout.THUMBNAIL_SIZE_OPTIONS)
                        if (selectedThumbnailSizeDp !in PortableCardLayout.THUMBNAIL_SIZE_OPTIONS) {
                            add(selectedThumbnailSizeDp)
                        }
                    }.sorted()
                    for (dpValue in thumbSizeOptions) {
                        val sizeDp = PortableCardLayout.normalizeThumbnailSizeDp(dpValue)
                        val label = if (sizeDp <= 0) strings.defaultOption else strings.dp(sizeDp)
                        ForestTextAction(
                            text = if (selectedThumbnailSizeDp == dpValue) strings.selected(label) else label,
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
                        Text(text = strings.highlightExpiring)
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
                        Text(text = strings.hideGlobalBar)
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
                        Text(text = strings.focusSearch)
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
                        Text(text = strings.minimizeOnCopy)
                    }
                }
                if (failed) SharedStatusMessage(error ?: strings.saveFailed)
                if (busy) Text(text = strings.saving)
            }
        },
        confirmButton = {
            ForestTextAction(text = strings.save, enabled = !busy, onClick = {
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
        dismissButton = { ForestTextAction(text = strings.cancel, onClick = onDismiss) }
    )
}
