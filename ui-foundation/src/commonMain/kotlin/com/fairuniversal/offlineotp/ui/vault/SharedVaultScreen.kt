package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.theme.ForestShape
import com.fairuniversal.offlineotp.ui.theme.ForestType

/**
 * Shared unlocked-vault screen scaffold across Android, Desktop and iOS.
 *
 * Hosts supply their chrome (`headerContent`), empty-state (`emptyContent`), and drag-reorderable
 * card list (`listContent`), while sharing the container background, empty/list switching, and
 * optional ephemeral toast banner.
 */
@Composable
fun SharedVaultScaffold(
    isEmpty: Boolean,
    modifier: Modifier = Modifier,
    backgroundColor: Color = ForestPalette.backgroundDeep,
    centerEmpty: Boolean = true,
    toast: String = "",
    onDismissToast: (() -> Unit)? = null,
    headerContent: @Composable ColumnScope.() -> Unit,
    emptyContent: @Composable () -> Unit,
    listContent: @Composable ColumnScope.() -> Unit
) {
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().background(backgroundColor)) {
            // One column at every size: edge to edge on a phone, centred at a readable measure on a
            // tablet or a resized desktop window. The host's system-bar/IME padding is outside this.
            SharedAdaptiveContent(modifier = Modifier.weight(1f)) {
                headerContent()
                if (isEmpty) {
                    if (centerEmpty) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            emptyContent()
                        }
                    } else {
                        emptyContent()
                    }
                } else {
                    listContent()
                }
            }
        }
        SharedFeedbackBanner(toast, onDismissToast)
    }
}

/** How hard the pointer asks the viewport to scroll while a card is lifted: 0 outside the edge
 * zones, then a linear ramp that reaches ±1 at the viewport's very edge — negative near the top
 * edge, positive near the bottom. A pointer resting just inside a zone therefore asks for a crawl,
 * and only a pointer pushed against the edge asks for the full step.
 */
fun sharedVaultViewportPull(
    pointerY: Float,
    viewportStartOffset: Int,
    viewportEndOffset: Int,
    edgePx: Float = 56f
): Float {
    val overStart = (viewportStartOffset + edgePx) - pointerY
    val overEnd = pointerY - (viewportEndOffset - edgePx)
    return when {
        overStart > 0f -> -minOf(1f, overStart / edgePx)
        overEnd > 0f -> minOf(1f, overEnd / edgePx)
        else -> 0f
    }
}

/**
 * Shared viewport auto-scroll step, in pixels, for one frame of a card drag.
 *
 * The step is a speed rather than a fixed hop: [elapsedMs] is the time that really passed since the
 * previous step, so the viewport travels the same distance per second on a 60 Hz phone, a 120 Hz
 * one and a desktop window drawing at whatever rate it likes. [maxStepMs] bounds what a stalled
 * frame may spend, so a hitch cannot turn into a jump.
 *
 * The scroll is a carry, not a throw: it must never be the thing that moves the row the person just
 * put down, which is the state they report as the entry being carried off at speed. Three parts of
 * the rule and one part of the caller's clock keep it there:
 *
 * * nothing moves until the pointer has rested inside the zone for [dwellMs], so a drag that merely
 *   *ends* near an edge — which is most one-row drags, since an edge zone is shorter than a card —
 *   never scrolls at all;
 * * the speed then eases in over [easeMs] instead of arriving at full strength on the first frame;
 * * nothing moves for [settleAfterSwapMs] after a swap has landed, so a row that was moved one
 *   place stays there;
 * * and the caller restarts [zoneMs] on that same swap (see `VaultDragScrollClock.swapped`), so
 *   every further row has to earn the dwell and the ease again. Clearing [zoneMs] is what turns a
 *   stream of travel into one card at a time.
 *
 * The ceiling is [rowsPerSecond] card heights per second — a walking pace of just over one card, so
 * a hold at the edge carries the row rather than flinging it — [rowHeightPx] being the lifted card's
 * own height: a tall card and a short one then read the same, and one continuous gesture cannot
 * travel faster than that however the host draws.
 *
 * [zoneMs] is how long the pointer has rested in the zone, and [settleMs] how long since the last
 * swap landed — 0 when this drag has not swapped anything yet. Both are the caller's bookkeeping;
 * this rule stays a pure function of them.
 */
fun sharedVaultViewportScroll(
    pull: Float,
    rowHeightPx: Float,
    elapsedMs: Long,
    zoneMs: Long,
    settleMs: Long,
    rowsPerSecond: Float = 1.2f,
    dwellMs: Long = 200L,
    easeMs: Long = 300L,
    settleAfterSwapMs: Long = 140L,
    maxStepMs: Long = 64L
): Float {
    if (pull == 0f || rowHeightPx <= 0f || elapsedMs <= 0L) return 0f
    if (zoneMs < dwellMs || settleMs in 1L until settleAfterSwapMs) return 0f
    val ease = minOf(1f, (zoneMs - dwellMs).toFloat() / easeMs.coerceAtLeast(1L))
    if (ease <= 0f) return 0f
    val seconds = minOf(elapsedMs, maxStepMs).toFloat() / 1000f
    return pull * rowsPerSecond * rowHeightPx * ease * seconds
}

/** Shared lifted-item container used by reorderable vault lists across Android, Desktop and iOS. */
@Composable
fun SharedVaultDraggedItemBox(
    dragging: Boolean,
    pointerY: Float,
    grabOffset: Float,
    itemOffsetPx: () -> Float,
    activeShadowElevation: Float = 8f,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer {
                if (dragging) {
                    translationY = pointerY - grabOffset - itemOffsetPx()
                    shadowElevation = activeShadowElevation
                }
            }
    ) {
        content()
    }
}

/** Common secondary-page navigation. Hosts retain Back/task/session authority. */
@Composable
fun SharedPageNavigation(onBack: (() -> Unit)?, enabled: Boolean = true,
                         strings: SharedNavigationStrings = SharedNavigationStrings(),
                         content: @Composable () -> Unit) {
    // A page is a whole screen, so the frame paints it: the iPhone composes its pages over the vault
    // and the navigation row has to cover it just as the body below already does.
    //
    // The page also owns its frame's keyboard: on a desktop, Escape is the back gesture every other
    // frame in the app answers to. The root takes focus so the key reaches it even when nothing
    // inside the page holds focus — a page has no text fields of its own — and consumes it, so the
    // host's back path runs instead of anything behind the page. On a build without an Escape key
    // the new modifiers change nothing.
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(onBack) {
        if (onBack != null) focusRequester.requestFocus()
    }
    Column(Modifier.fillMaxSize().background(ForestPalette.backgroundDeep)
        .then(if (onBack != null) Modifier.focusRequester(focusRequester).focusable() else Modifier)
        .then(if (onBack != null) Modifier.onPreviewKeyEvent { event ->
            if (event.key == Key.Escape) {
                if (event.type == KeyEventType.KeyUp && enabled) onBack.invoke()
                true
            } else false
        } else Modifier)) {
        // Secondary pages follow the vault's one adaptive rule instead of each choosing an inset.
        SharedAdaptiveContent(modifier = Modifier.weight(1f)) {
            onBack?.let { ForestTextAction(text = strings.back, onClick = it, enabled = enabled) }
            Box(Modifier.weight(1f).fillMaxWidth()) { content() }
        }
    }
}

/** Shared transient feedback, independent of platform Toast/Snackbar windows. */
@Composable
fun SharedFeedbackBanner(message: String, onDismiss: (() -> Unit)?) {
    if (message.isNotEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Text(
                text = message,
                style = ForestType.body,
                color = ForestPalette.textPrimary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    .padding(horizontal = 24.dp, vertical = 32.dp)
                    .clip(ForestShape.card)
                    .background(ForestPalette.surfaceElevated)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .let { base ->
                        if (onDismiss != null) base.then(Modifier.clickable(onClick = onDismiss)) else base
                    }
            )
        }
    }
}


/** Embed the same feedback surface over any app-owned page. Hosts own expiry and authority. */
@Composable
fun SharedFeedbackPage(message: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        content()
        SharedFeedbackBanner(message, onDismiss)
    }
}
