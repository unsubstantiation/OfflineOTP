package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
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
import kotlinx.coroutines.delay
import kotlin.time.TimeSource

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
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 12.dp),
    spacingDp: Int = 4, shadow: Float = 8f,
    cardContent: @Composable (T) -> Unit
) {
    val listState = rememberLazyListState()
    val latestCards by rememberUpdatedState(cards)
    val latestCanMove by rememberUpdatedState(canMove)
    val latestOnMove by rememberUpdatedState(onMove)
    val drag = remember { VaultDragSession() }
    val dragScroll = remember { VaultDragScrollClock() }
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var pointerY by remember { mutableStateOf(0f) }
    var grabOffset by remember { mutableStateOf(0f) }
    // A long press alone is not a drag: until the pointer has actually moved, resting inside an edge
    // zone — where the top row's own press usually starts — must not scroll anything.
    var dragged by remember { mutableStateOf(false) }
    fun endDrag() { drag.cancel(); dragScroll.reset(); dragged = false; draggingId = null }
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
        val direction = portableEntryDragDirection(id, heldCenterY(), order, visible)
        if (direction == 0 || !movable(item, direction) || !drag.request(direction, order)) return false
        // A swap restarts the settle pause and the rest as well: the row the user just moved must not
        // be carried on, and the next one is a fresh decision rather than a continuation.
        dragScroll.swapped()
        latestOnMove(item, direction)
        return true
    }
    LaunchedEffect(filterKey) { endDrag() }
    // The viewport auto-scroll used to be a fixed hop of up to ten pixels per iteration, decided
    // only by where the pointer was: the moment a drag ended inside an edge zone — which most
    // one-row drags do, since a zone is shorter than a card — the list bolted. It is now a speed
    // with a dwell, an ease-in, a pause after every swap and a rest that a swap starts over,
    // budgeted by the time that actually passed, and it stops as soon as the held row has nowhere
    // further to go.
    LaunchedEffect(draggingId) {
        var last = TimeSource.Monotonic.markNow()
        // A crawl is a fraction of a pixel a frame, and the list moves in whole pixels: the
        // remainder is carried to the next frame instead of being swallowed one frame at a time.
        var pendingPx = 0f
        while (draggingId != null) {
            val info = listState.layoutInfo
            val elapsedMs = last.elapsedNow().inWholeMilliseconds.coerceAtLeast(0L)
            last = TimeSource.Monotonic.markNow()
            val pull = sharedVaultViewportPull(pointerY, info.viewportStartOffset, info.viewportEndOffset)
            dragScroll.advance(elapsedMs, inZone = dragged && pull != 0f)
            val held = info.visibleItemsInfo.firstOrNull { (it.key as? Long) == draggingId }
            val rowHeight = held?.size?.toFloat()
                ?: (info.viewportEndOffset - info.viewportStartOffset).coerceAtLeast(1) / 8f
            val scroll = sharedVaultViewportScroll(
                pull = pull, rowHeightPx = rowHeight, elapsedMs = elapsedMs,
                zoneMs = dragScroll.zoneMs, settleMs = dragScroll.settleMs
            )
            val item = latestCards.firstOrNull { key(it) == draggingId }
            if (scroll == 0f) {
                pendingPx = 0f
            } else if (!drag.waiting && item != null && movable(item, if (scroll < 0f) -1 else 1)) {
                pendingPx += scroll
                val step = pendingPx.toInt().toFloat()
                if (step != 0f) {
                    pendingPx -= step
                    listState.scrollBy(step)
                }
            }
            moveIfNeeded(); delay(16)
        }
    }
    LazyColumn(state = listState, contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(spacingDp.dp),
        modifier = Modifier.fillMaxSize().pointerInput(Unit) {
            detectDragGesturesAfterLongPress(
                onDragStart = { position ->
                    val hit = listState.layoutInfo.visibleItemsInfo.firstOrNull { position.y >= it.offset && position.y < it.offset + it.size }
                    val item = latestCards.firstOrNull { key(it) == hit?.key }
                    if (item != null && (movable(item, -1) || movable(item, 1)) && drag.start(key(item), latestCards.map(key))) {
                        dragScroll.reset(); dragged = false
                        draggingId = key(item); pointerY = position.y; grabOffset = position.y - checkNotNull(hit).offset
                    }
                },
                onDrag = { change, amount ->
                    if (draggingId != null) {
                        change.consume()
                        if (amount.y != 0f) dragged = true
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

/**
 * The bookkeeping the shared auto-scroll rule deliberately does not keep, because it is a pure
 * function of it: how long the pointer has rested inside an edge zone, and how long the swap that
 * landed last has had to settle.
 *
 * The clock counts only the time handed to it, so a stalled frame earns neither a longer rest nor a
 * bigger step, and [settleMs] stays 0 until this drag has swapped something — which the rule reads
 * as nothing to settle yet.
 */
internal class VaultDragScrollClock {
    var zoneMs: Long = 0L; private set
    var settleMs: Long = 0L; private set
    fun reset() { zoneMs = 0L; settleMs = 0L }
    fun advance(elapsedMs: Long, inZone: Boolean) {
        if (elapsedMs <= 0L) return
        zoneMs = if (inZone) zoneMs + elapsedMs else 0L
        if (settleMs > 0L) settleMs += elapsedMs
    }
    /**
     * A swap just landed: the row the person moved stays where they put it. The short pause covers
     * the settle, and the rest starts over, so the next row is not carried on by the speed the
     * gesture had already reached — it has to earn the dwell and the ease again.
     */
    fun swapped() { zoneMs = 0L; settleMs = 1L }
}
