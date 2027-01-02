package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.fairuniversal.offlineotp.ui.portable.*

/** Sole card/action/code renderer. Native/JVM adapters supply values and commands, not widgets. */
@Composable
fun SharedVaultRenderedCard(content: VaultCardContent, artwork: VaultArtwork?,
                            strings: SharedCodeAreaStrings = SharedCodeAreaWording.of(),
                            dispatch: (String) -> Unit) {
    SharedVaultEntryCard(
        title = content.title, subtitle = content.subtitle, revealed = content.revealed,
        showThumbnail = content.showThumbnail, thumbnailSizeDp = content.thumbnailSizeDp,
        tileSeed = content.tileSeed,
        artworkSlot = if (content.showThumbnail) { {
            SharedIssuerArtwork(thumbnailName = content.thumbnailName, title = content.title,
                sizeDp = content.thumbnailSizeDp, artwork = artwork, seed = content.tileSeed)
        } } else null,
        scrollLabels = content.scrollLabels, labelSizeSp = content.labelSizeSp, labelMaxLines = content.labelMaxLines,
        verticalPaddingDp = content.verticalPaddingDp, outerVerticalPaddingDp = content.outerVerticalPaddingDp,
        codeBelowIdentity = content.codeBelowIdentity, showCodeArea = content.showCodeArea,
        customPeriodLabel = content.customPeriodLabel,
        detailLabel = content.detailLabel,
        revealedContent = content.revealedContent, isNote = content.isNote,
        onClick = content.onTap?.let { key -> { dispatch(key) } },
        onDoubleClick = content.onDoubleTap?.let { key -> { dispatch(key) } },
        codeAreaContent = {
            SharedVaultCodeArea(
                displayedToken = content.token, tokenVisible = content.tokenVisible, showsExpiry = content.expiring,
                previousToken = content.previousToken, showCountdown = content.showCountdown,
                progress = content.progress, remainingSeconds = content.remainingSeconds,
                showSecondsText = content.showSecondsText, pinRequired = content.pinRequired,
                pinRequiredLabel = content.pinRequiredLabel, counterText = content.counterText, noCodeLabel = content.noCodeLabel,
                contentDescription = if (content.tokenVisible) {
                    content.token?.let { token -> strings.codeDescription(token.toCharArray().joinToString(" ")) }
                } else null,
                strings = strings
            )
        },
        actionsContent = {
            content.actions.forEach { command ->
                ForestTextAction(text = command.label, enabled = command.enabled, contentDescription = command.description,
                    onClick = { if (command.enabled) dispatch(command.key) },
                    onLongClick = command.longPress?.let { key -> { if (command.enabled) dispatch(key) } })
            }
        }
    )
}

 /**
 * Sole production list/drag implementation. Keys must be frame-stable identities, not visible row
 * positions. Filter/session changes cancel gestures. Callers own native mutation authorization.
 *
 * [reorder] turns on the two arrows at the left of every row — the manual-order control — and is the
 * only difference between a list the user can reorder by hand and a plain list. Both the arrows and
 * the long-press drag ask the same question ([movable]) before they act, so a row cannot be dropped
 * where its own buttons would refuse to send it.
 */
@Composable
fun <T> SharedVaultList(
    cards: List<T>, key: (T) -> Long, filterKey: Any?,
    canMove: (T, Int) -> Boolean, onMove: (T, Int) -> Unit,
    reorder: SharedReorderStrings? = null,
    contentPadding: PaddingValues = PaddingValues(start = 12.8.dp, end = 12.8.dp, top = 2.dp, bottom = 12.dp),
    spacingDp: Int = 4, shadow: Float = 8f,
    cardContent: @Composable (T) -> Unit
) {
    val listState = rememberLazyListState()
    val latestCards by rememberUpdatedState(cards)
    val latestCanMove by rememberUpdatedState(canMove)
    val latestOnMove by rememberUpdatedState(onMove)
    val drag = remember { VaultDragSession() }
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var pointerY by remember { mutableStateOf(0f) }
    var grabOffset by remember { mutableStateOf(0f) }
    fun endDrag() { drag.cancel(); draggingId = null }
    // One answer for the arrows and for the drag: the row may move that way only if the host authorizes
    // it *and* there is a row to swap with. Asking the host alone would offer a first row an up arrow.
    fun movable(item: T, direction: Int): Boolean {
        val order = latestCards
        val position = order.indexOfFirst { key(it) == key(item) }
        if (position < 0 || position + direction !in order.indices) return false
        return latestCanMove(item, direction)
    }
    /** Swap timing follows the lifted card's centre, not the raw finger: a swap commits when the
     *  card itself arrives at the neighbour — the same travel for a top-grab and a bottom-grab —
     *  which is what makes the movement feel like a normal sorter instead of racing the finger. */
    fun heldCenterY(): Float {
        val held = listState.layoutInfo.visibleItemsInfo.firstOrNull { (it.key as? Long) == draggingId }
        return if (held == null) pointerY else pointerY - grabOffset + held.size / 2f
    }
    fun moveIfNeeded(): Boolean {
        val id = draggingId ?: return false
        val current = latestCards
        val item = current.firstOrNull { key(it) == id } ?: run { endDrag(); return false }
        val order = current.map(key)
        if (!drag.adopt(order)) { if (drag.held == null) endDrag(); return false }
        val visible = listState.layoutInfo.visibleItemsInfo.mapNotNull { info ->
            (info.key as? Long)?.let { PortableEntryDragBounds(it, info.offset.toFloat(), info.size.toFloat()) }
        }
        // The frame that carries the host's adopted order composes before the column re-lays out, so for
        // one pass the rows still sit at their previous offsets while [order] already reflects the swap.
        // Comparing the lifted card's centre against those stale midpoints computes a direction that
        // reverses the swap just committed — the card moves back, the host re-adopts, and the pair swaps
        // back and forth forever. Wait for the laid-out rows to agree with the order before a direction
        // may drive a swap; once they agree the geometry is consistent and a fast drag still crosses each
        // midpoint in turn.
        if (!layoutMatchesOrder(visible, order)) return false
        val direction = portableEntryDragDirection(id, heldCenterY(), order, visible)
        // Each midpoint the lifted card's centre crosses commits one swap, so a drag carried far or
        // fast moves the row as many places as it crosses. The session's request/adopt pair already
        // refuses a second swap for the same crossing until the host's move has landed, so a finger
        // held past one midpoint cannot cycle the list. Requiring the card to return to its own band
        // between swaps — the previous settle gate — capped a fast drag at a single place: the card
        // was drawn at the finger but the list reordered only one row, so releasing it lost the
        // position it appeared to reach.
        if (direction == 0 || !movable(item, direction) || !drag.request(direction, order)) return false
        latestOnMove(item, direction)
        return true
    }
    LaunchedEffect(filterKey) { endDrag() }
    LazyColumn(state = listState, contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(spacingDp.dp),
        modifier = Modifier.fillMaxSize().pointerInput(Unit) {
            detectDragGesturesAfterLongPress(
                onDragStart = { position ->
                    val hit = listState.layoutInfo.visibleItemsInfo.firstOrNull { position.y >= it.offset && position.y < it.offset + it.size }
                    val item = latestCards.firstOrNull { key(it) == hit?.key }
                    if (item != null && (movable(item, -1) || movable(item, 1)) && drag.start(key(item), latestCards.map(key))) {
                        draggingId = key(item); pointerY = position.y; grabOffset = position.y - checkNotNull(hit).offset
                    }
                },
                onDrag = { change, amount ->
                    if (draggingId != null) {
                        change.consume()
                        pointerY += amount.y
                        moveIfNeeded()
                    }
                },
                onDragEnd = { endDrag() }, onDragCancel = { endDrag() }
            )
        }
    ) {
        items(items = cards, key = key) { card ->
            SharedVaultDraggedItemBox(dragging = draggingId == key(card), pointerY = pointerY, grabOffset = grabOffset,
                itemOffsetPx = { (listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key(card) }?.offset ?: 0).toFloat() },
                activeShadowElevation = shadow) {
                if (reorder == null) {
                    cardContent(card)
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SharedVaultReorderColumn(
                            canMoveUp = movable(card, -1), canMoveDown = movable(card, 1),
                            onMoveUp = { latestOnMove(card, -1) }, onMoveDown = { latestOnMove(card, 1) },
                            strings = reorder
                        )
                        Box(modifier = Modifier.weight(1f)) { cardContent(card) }
                    }
                }
            }
        }
    }
}
