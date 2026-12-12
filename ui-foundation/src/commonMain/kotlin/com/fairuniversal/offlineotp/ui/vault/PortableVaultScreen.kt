package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.fairuniversal.offlineotp.ui.portable.PortableCardCommands
import com.fairuniversal.offlineotp.ui.portable.PortableVaultWording
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.portable.*
import com.fairuniversal.offlineotp.ui.theme.ForestPalette
import com.fairuniversal.offlineotp.ui.theme.ForestType

/**
 * Portable unlocked vault screen. It fills [SharedVaultPage]'s slots with the shared top bar,
 * search field, category/tag/sort bars, empty state and rendered cards, so its layout is the same
 * one Android and the desktop draw and every difference left is content this host supplies.
 */
@Composable
fun PortableVaultScreen(
    state: PortableVaultState,
    onTab: (Int) -> Unit,
    onQuery: (String) -> Unit,
    onTag: (String) -> Unit,
    onClearTags: () -> Unit,
    onTool: (String) -> Unit,
    onCard: (Int, String) -> Unit,
    onDismissToast: () -> Unit,
    cardLayout: PortableCardLayout = PortableCardLayout.DEFAULT,
    artwork: VaultArtwork? = null,
    strings: PortableVaultScreenStrings = PortableVaultScreenStrings()
) {
    val filterKey = listOf(
        state.tabs.indexOfFirst { it.selected },
        state.query,
        state.sortLabel,
        state.includeUntagged,
        state.tags.filter { it.selected }.joinToString("\n") { it.label }
    )
    val tagChips = state.tags.map { tag -> strings.countText(tag.label, tag.count) to tag.selected } +
        if (state.untaggedCount > 0 || state.includeUntagged)
            listOf(strings.countText(strings.untagged, state.untaggedCount) to state.includeUntagged) else emptyList()
    SharedVaultScreenContent(
        cards = state.cards, key = { it.stableId }, filterKey = filterKey,
        canMove = { card, _ -> card.canReorder },
        onMove = { card, direction -> onCard(card.index, if (direction < 0) PortableCardCommands.MOVE_UP else PortableCardCommands.MOVE_DOWN) },
        cardContent = { portableCardContent(it, state, cardLayout) },
        onCardCommand = { card, command -> onCard(card.index, command) },
        title = strings.appName, countLabel = state.countLabel,
        lock = VaultScreenAction(strings.lock, strings.lockDescription) { onTool("lock") },
        fallbackActions = listOf(
            VaultScreenAction(strings.add, strings.addEntryDescription) { onTool("add") },
            VaultScreenAction(strings.sort, strings.sortDescription) { onTool("sort") },
            VaultScreenAction(strings.importAction, strings.backupsDescription) { onTool("backups") },
            VaultScreenAction(strings.settings) { onTool("settings") }
        ),
        hasEntries = state.hasEntriesInAnyTab,
        globalProgress = state.globalProgress,
        globalExpiring = state.highlightExpiringTokens && state.globalExpiring,
        hideGlobalTimeout = state.hideGlobalTimeout,
        toolGroups = state.toolGroups,
        add = VaultScreenAction(strings.addEntryLabel, strings.addEntryDescription) { onTool("add") },
        toolsLabel = strings.tools, closeToolsLabel = strings.close, onTool = onTool, toolsDescription = strings.toolsDescription,
        query = state.query, searchHint = strings.searchHint,
        focusSearchOnStart = state.focusSearchOnStart, onQuery = onQuery,
        tabs = state.tabs.map { strings.countText(it.label, it.count) to it.selected }, onTab = onTab,
        tags = tagChips,
        onTag = { index -> onTag(state.tags.getOrNull(index)?.label ?: PortableVaultWording.UNTAGGED_KEY) },
        tagRule = VaultScreenAction(strings.tagRuleTitle(state.tagFunctionality), strings.tagRuleDescription) { onTool("tagRule") },
        clearFilters = if (state.hasActiveFilter) VaultScreenAction(strings.clear, strings.clearDescription, onClearTags) else null,
        sortLabel = strings.sort, sortOptions = state.sortOptions.map { it.label to it.selected },
        onSort = { index -> onTool("sortIndex:$index") },
        emptyTitle = state.emptyTitle, emptyMessage = state.emptyMessage,
        emptyAction = if (!state.hasActiveFilter)
            VaultScreenAction(state.emptyActionLabel, strings.addEntryDescription) { onTool("add") } else null,
        toast = state.toast, onDismissToast = onDismissToast, artwork = artwork
    )
}

/**
 * One renderer for the portable row-based surfaces (restore, exports, preferences, hardware): the
 * same body, and therefore the same rows, that the pages draw.
 *
 * A host validates every change and action; nothing here decides anything.
 */
@Composable
fun PortableSurfaceDialog(
    state: PortableSurfaceState,
    onChange: (String, String) -> Unit,
    onAction: (String) -> Unit,
    onDismiss: () -> Unit
) {
    SharedDialogFrame(
        title = state.title,
        onDismiss = onDismiss,
        confirmLabel = if (state.showConfirm) state.confirmLabel else null,
        onConfirm = { onAction(PortableCardCommands.CONFIRM) },
        confirmEnabled = !state.busy,
        dismissLabel = state.dismissLabel,
        // Whole-surface busy blocks dismissal. Cancellable hardware work instead disables
        // individual rows, leaving state.busy false and the close/cancel action available.
        dismissEnabled = !state.busy,
        content = {
            SharedSurfaceBody(
                sections = state.sections.map { section ->
                    SurfaceSection(section.title, section.rows.map { it.asSurfaceRow() })
                },
                enabled = !state.busy,
                message = state.message,
                onChange = onChange,
                onAction = onAction
            )
        }
    )
}
