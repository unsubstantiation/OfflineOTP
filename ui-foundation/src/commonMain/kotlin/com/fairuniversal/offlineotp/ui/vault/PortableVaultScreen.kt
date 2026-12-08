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
    SharedVaultScreenRoot(
        isEmpty = state.cards.isEmpty(),
        policy = SharedVaultHeaderPolicy.of(
            hasTools = state.toolGroups.isNotEmpty(),
            hasTags = state.tags.isNotEmpty(),
            hasSort = state.sortOptions.isNotEmpty(),
            hideGlobalTimeout = state.hideGlobalTimeout,
            hasEntries = state.cards.isNotEmpty(),
            globalProgress = state.globalProgress,
            // The iPhone keeps its countdown and its app bar while its controls are hidden.
            progressFollowsControls = false,
            topBarFollowsControls = false
        ),
        toast = state.toast,
        onDismissToast = onDismissToast,
        topBar = @Composable {
            SharedVaultTopBar(
                title = strings.appName,
                countLabel = state.countLabel,
                trailingActions = {
                    if (state.toolGroups.isEmpty()) {
                        ForestTextAction(strings.add, onClick = { onTool("add") }, contentDescription = strings.addEntryDescription)
                        ForestTextAction(strings.sort, onClick = { onTool("sort") }, contentDescription = strings.sortDescription)
                        ForestTextAction(strings.importAction, onClick = { onTool("backups") }, contentDescription = strings.backupsDescription)
                        ForestTextAction(strings.settings, onClick = { onTool("settings") }, contentDescription = strings.settings)
                    }
                    ForestTextAction(strings.lock, onClick = { onTool("lock") }, contentDescription = strings.lockDescription)
                }
            )
        },
        progress = {
            SharedVaultGlobalProgressBar(
                progress = state.globalProgress,
                expiring = state.highlightExpiringTokens && state.globalExpiring
            )
        },
        tools = {
            SharedVaultToolsBar(
                addLabel = strings.addEntryLabel,
                onAdd = { onTool("add") },
                toolsLabel = strings.tools,
                closeLabel = strings.close,
                groups = state.toolGroups,
                onSelectTool = onTool,
                addContentDescription = strings.addEntryDescription,
                toolsContentDescription = strings.toolsDescription
            )
        },
        search = @Composable {
            SharedVaultSearchField(
                value = state.query,
                hint = strings.searchHint,
                onValueChange = onQuery,
                focusOnStart = state.focusSearchOnStart
            )
        },
        categories = @Composable {
            SharedVaultCategoryBar(
                tabs = state.tabs.map { tab -> strings.countText(tab.label, tab.count) to tab.selected },
                onSelect = onTab,
                horizontalPaddingDp = 0
            )
        },
        tags = {
            SharedVaultTagBar(
                // The untagged chip is the page's: the state carries how many rows it would match,
                // and the selection. A host that has no untagged rows and no untagged filter shows none.
                chips = state.tags.map { tag -> strings.countText(tag.label, tag.count) to tag.selected } +
                    if (state.untaggedCount > 0 || state.includeUntagged) {
                        listOf(strings.countText(strings.untagged, state.untaggedCount) to state.includeUntagged)
                    } else {
                        emptyList()
                    },
                onToggleChip = { index ->
                    val tag = state.tags.getOrNull(index)
                    // The untagged chip answers with the key, never with the word it draws.
                    onTag(tag?.label ?: PortableVaultWording.UNTAGGED_KEY)
                },
                horizontalPaddingDp = 0,
                leadingContent = {
                    ForestTextAction(
                        text = strings.tagRuleTitle(state.tagFunctionality),
                        onClick = { onTool("tagRule") },
                        color = ForestPalette.textSecondary,
                        contentDescription = strings.tagRuleDescription
                    )
                },
                trailingContent = if (state.hasActiveFilter) {
                    {
                        ForestTextAction(strings.clear, onClick = onClearTags, color = ForestPalette.warning,
                            contentDescription = strings.clearDescription)
                    }
                } else null
            )
        },
        sort = {
            SharedVaultSortBar(
                label = strings.sort,
                options = state.sortOptions.map { option -> option.label to option.selected },
                onSelect = { index -> onTool("sortIndex:$index") }
            )
        },
        empty = {
            SharedVaultEmptyState(
                title = state.emptyTitle,
                description = state.emptyMessage,
                actionLabel = if (!state.hasActiveFilter) state.emptyActionLabel else null,
                actionDescription = strings.addEntryDescription,
                onAction = if (!state.hasActiveFilter) {
                    { onTool("add") }
                } else null
            )
        },
        list = {
            SharedVaultList(cards = state.cards, key = { it.stableId }, filterKey = filterKey,
                canMove = { card, _ -> card.canReorder },
                onMove = { card, direction -> onCard(card.index, if (direction < 0) PortableCardCommands.MOVE_UP else PortableCardCommands.MOVE_DOWN) }
            ) { card ->
                SharedVaultRenderedCard(portableCardContent(card, state, cardLayout), artwork) { command -> onCard(card.index, command) }
            }
        }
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
        // A busy surface keeps its cancel action, as it did before the frame.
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
