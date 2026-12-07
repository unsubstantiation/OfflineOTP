package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.theme.ForestShape
import com.fairuniversal.offlineotp.ui.theme.ForestType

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
    Text(
        text = text,
        style = style,
        color = if (enabled) color else ForestPalette.textHint,
        maxLines = 1,
        modifier = Modifier
            .clip(ForestShape.chip)
            .combinedClickable(enabled = enabled, onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .then(if (contentDescription == null) Modifier else Modifier.semantics {
                this.contentDescription = contentDescription
            })
    )
}

/**
 * The one dialog frame: title, bounded scrolling body, status line, one action row.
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, style = ForestType.title, color = ForestPalette.textPrimary) },
        text = {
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
        },
        confirmButton = {
            if (confirmLabel != null && onConfirm != null) {
                ForestTextAction(text = confirmLabel, enabled = confirmEnabled, onClick = onConfirm)
            }
        },
        dismissButton = {
            if (dismissLabel != null) {
                ForestTextAction(text = dismissLabel, enabled = dismissEnabled, onClick = onDismiss)
            }
        }
    )
}
