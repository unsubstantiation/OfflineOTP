package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.theme.ForestShape
import com.fairuniversal.offlineotp.ui.theme.ForestType
import com.fairuniversal.offlineotp.ui.vault.ForestText

/** A clickable label, the only button style the shared UI uses. */
@Composable
fun ForestTextAction(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    color: Color = ForestPalette.accent,
    contentDescription: String? = null,
    style: TextStyle = ForestType.label
) {
    val hover = rememberForestHover()
    ForestText(
        text = text,
        style = style,
        color = if (enabled) color else ForestPalette.textHint,
        maxLines = 1,
        modifier = Modifier
            .clip(ForestShape.chip)
            .forestHover(hover, enabled = enabled)
            .combinedClickable(enabled = enabled, onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 10.dp, vertical = 3.dp)
            .then(if (contentDescription == null) Modifier else Modifier.semantics {
                this.contentDescription = contentDescription
            })
    )
}

/**
 * The one dialog frame: scrim, card, title, bounded scrolling body, status line, one action row.
 *
 * Forty-seven shared dialogs each spelled this out, and the differences were visible: twenty-two
 * scrolled their body, four capped its height and the rest had no scroll at all (so a long warning
 * was simply cut off); four used Material's `TextButton` while every other action in the app is a
 * [ForestTextAction]; and whether `busy` disables the buttons held on some dialogs and not others. A frame
 * cannot drift, so the differences stop here: the body always scrolls inside
 * [SurfaceRowMetrics.DIALOG_MAX_HEIGHT_DP], the status line is always the shared live-region message,
 * and confirm/dismiss are always the app's action, in that order. The two are gated separately on
 * purpose: a busy dialog still offers its cancel action, while its confirm action stops accepting
 * taps.
 *
 * A dialog that needs something a frame cannot express — a camera preview, a QR matrix, a spinner —
 * still passes it through [content]; the frame owns the chrome, never the content.
 *
 * The frame draws that chrome itself — the dimming scrim and the card — instead of asking Material
 * for an `AlertDialog`. That call was the last place the builds' dialogs stopped looking alike:
 * it puts the dialog in a window of its own on Android and draws it inside the existing window on
 * the desktop, so one shared form arrived with two dimmings, two elevations, two widths and two
 * back behaviours. The content above it was already one implementation for every build, and both
 * hosts already compose their surfaces inside the same `OfflineOtpWorkspace` pass, so drawing the
 * card here is what makes the two dialogs the same dialog. The card's width and padding are stated
 * in [SurfaceRowMetrics] rather than inherited from a window that has none of its own.
 *
 * Back is the host's to route, because a window was what used to route it. The rule every host
 * follows is the one Android's Activities implement: back (or Escape) closes the dialog on top
 * and nothing else runs; with no dialog on top the host keeps its own back behaviour. Android
 * routes it from the Activities (`dismissComposeDialogOnBack` over `ComposeDialogHostStack`, one
 * line per Activity — the composable layer deliberately carries no `androidx.activity`
 * dependency); the portable stack states the same rule for its hosts (a null surface update
 * dismisses only the dialog slot). Escape itself is the frame's, on every host that has the
 * key (chunk C13): the root takes focus when the dialog appears — the same move
 * `SharedPageNavigation` makes for pages — and answers Escape with the same [onDismiss] the
 * scrim and the dismiss action use, consuming the key so nothing behind the dialog runs. The
 * frame's own scrim answers taps, which is what Material's scrim did.
 */
@Composable
fun SharedDialogFrame(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
    dismissLabel: String? = null,
    confirmLabel: String? = null,
    onConfirm: (() -> Unit)? = null,
    confirmEnabled: Boolean = true,
    dismissEnabled: Boolean = true,
    message: String? = null
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    Box(
        Modifier
            .fillMaxSize()
            .background(ForestPalette.scrim)
            // A tap outside the card closes the dialog, exactly as the platform scrim did. The card
            // below swallows its own taps, so a tap inside a dialog is never a request to close it.
            .combinedClickable(onClick = onDismiss)
            // Escape closes the top dialog and nothing else runs (chunk C13): the root holds
            // focus so the key reaches the frame even when nothing inside the dialog does, and
            // the preview handler consumes it before the page or vault behind can act on it.
            .focusRequester(focusRequester).focusable()
            .onPreviewKeyEvent { event ->
                if (event.key == Key.Escape) {
                    if (event.type == KeyEventType.KeyUp) onDismiss()
                    true
                } else false
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .padding(horizontal = SurfaceRowMetrics.DIALOG_INSET_DP.dp,
                    vertical = SurfaceRowMetrics.DIALOG_INSET_VERTICAL_DP.dp)
                .widthIn(max = SurfaceRowMetrics.DIALOG_MAX_WIDTH_DP.dp)
                .clip(ForestShape.dialog)
                .background(ForestPalette.surfaceElevated)
                .combinedClickable(onClick = {})
                .padding(horizontal = SurfaceRowMetrics.DIALOG_CARD_PADDING_DP.dp,
                    vertical = SurfaceRowMetrics.DIALOG_CARD_VERTICAL_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(SurfaceRowMetrics.DIALOG_CONTENT_SPACING_DP.dp)
        ) {
            ForestText(text = title, style = ForestType.title, color = ForestPalette.textPrimary)
            Column(
                Modifier
                    .heightIn(max = SurfaceRowMetrics.DIALOG_MAX_HEIGHT_DP.dp)
                    .verticalScroll(rememberScrollState()),
                // The body has a rhythm like every other surface in the app. It had none: a dialog's
                // children were laid flush, so a paragraph sat against the toggle under it while the
                // same two elements were 12 dp apart on a page.
                verticalArrangement = Arrangement.spacedBy(SurfaceRowMetrics.DIALOG_CONTENT_SPACING_DP.dp)
            ) {
                content()
                // The status slot is part of the frame, so a failure cannot land inside one dialog's
                // layout and outside another's.
                SharedStatusMessage(message)
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(
                    SurfaceRowMetrics.DIALOG_ACTION_SPACING_DP.dp, Alignment.End
                )
            ) {
                if (dismissLabel != null) {
                    ForestTextAction(text = dismissLabel, enabled = dismissEnabled, onClick = onDismiss)
                }
                if (confirmLabel != null && onConfirm != null) {
                    ForestTextAction(text = confirmLabel, enabled = confirmEnabled, onClick = onConfirm)
                }
            }
        }
    }
}
