package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.fairuniversal.offlineotp.ui.portable.PortableToolGroup
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.theme.ForestType
import com.fairuniversal.offlineotp.ui.vault.ForestText

/** Shared grouped tools/settings dialog across Android, Desktop and iOS. */
@Composable
fun SharedVaultToolsDialog(
    title: String,
    groups: List<PortableToolGroup>,
    closeLabel: String = "Close",
    message: String = "",
    onSelectTool: (String) -> Unit,
    onDismiss: () -> Unit
) {
    SharedDialogFrame(
        title = title,
        onDismiss = onDismiss,
        dismissLabel = closeLabel,
        content = { SharedVaultToolGroups(groups, message, onSelectTool = onSelectTool) }
    )
}

/**
 * Shared grouped action body for modal tools and full-page backup overviews.
 *
 * The rows are the page's own `PortableToolGroup`s projected onto [SurfaceRow], so a page, a sheet and
 * the iPhone's row dialogs all draw the same row through [SharedSurfaceBody].
 */
@Composable
fun SharedVaultToolGroups(groups: List<PortableToolGroup>, message: String = "", enabled: Boolean = true,
                          onSelectTool: (String) -> Unit) {
    SharedSurfaceBody(
        sections = groups.filter { it.items.isNotEmpty() }.map { group ->
            SurfaceSection(group.title, group.items.map { it.asSurfaceRow() })
        },
        enabled = enabled,
        message = message,
        onAction = onSelectTool
    )
}

/** Persistent in-page/form feedback. Hosts own message lifetime and must not include secrets. */
@Composable
fun SharedStatusMessage(message: String?, modifier: Modifier = Modifier, warning: Boolean = true) {
    if (!message.isNullOrEmpty()) {
        ForestText(text = message, style = ForestType.body,
            color = if (warning) ForestPalette.warning else ForestPalette.textPrimary,
            modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}
