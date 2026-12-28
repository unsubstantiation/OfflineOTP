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

/** Shared viewport auto-scroll step used while dragging a vault entry near the top or bottom edge.
 *
 * The step ramps linearly from zero at the edge boundary to [stepPx] at the viewport's very edge,
 * so a finger resting just inside the zone scrolls gently instead of bolting at full speed — the
 * way a normal sorter behaves. [stepPx] is therefore the maximum step, not a constant one.
 */
fun sharedVaultViewportScroll(
    pointerY: Float,
    viewportStartOffset: Int,
    viewportEndOffset: Int,
    edgePx: Float = 56f,
    stepPx: Float = 10f
): Float {
    val overStart = (viewportStartOffset + edgePx) - pointerY
    val overEnd = pointerY - (viewportEndOffset - edgePx)
    return when {
        overStart > 0f -> -stepPx * minOf(1f, overStart / edgePx)
        overEnd > 0f -> stepPx * minOf(1f, overEnd / edgePx)
        else -> 0f
    }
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
