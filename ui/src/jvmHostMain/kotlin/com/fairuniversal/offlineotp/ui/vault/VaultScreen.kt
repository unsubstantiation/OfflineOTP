package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The vault screen, shared by every Compose host.
 *
 * Vault data remains stateless (only the Tools menu owns ephemeral visibility): [state] is one immutable frame and every interaction goes back out
 * through [actions]. That is what makes the Android `ComposeView` and the desktop window the same
 * code, and it keeps the frame free of entries, keys and session authority — a stale frame can only
 * ask the host to do something, and the host re-checks the session when it does.
 *
 * The host owns the clock: rebuild [VaultUiState] from `rememberNowMillis()` and
 * `VaultProjection.snapshot(..)` and only this screen recomposes once per second.
 */
@Composable
fun VaultScreen(
    state: VaultUiState,
    strings: VaultStrings,
    actions: VaultActions,
    modifier: Modifier = Modifier,
    appearance: VaultAppearance = VaultAppearance(),
    artwork: VaultArtwork? = null,
    toast: String = "",
    onDismissToast: (() -> Unit)? = null
) {
    val tools = VaultTool.available(actions)
    val addLabel = strings.addEntryTitle(state.filter.category)
    SharedVaultScreenContent(
        cards = state.cards, key = { it.id }, filterKey = state.filter,
        canMove = { card, direction -> if (direction < 0) card.canMoveUp && actions.onMoveUp != null else card.canMoveDown && actions.onMoveDown != null },
        onMove = { card, direction -> if (direction < 0) actions.onMoveUp?.invoke(card) else actions.onMoveDown?.invoke(card) },
        cardContent = { vaultCardContent(it, strings, appearance, actions) },
        onCardCommand = { card, command -> dispatchVaultCardCommand(card, command, actions) },
        title = strings.appTitle, countLabel = countLabel(state, strings),
        lock = VaultScreenAction(strings.lockAction, invoke = actions.onLock),
        showControls = appearance.showControls, hasEntries = state.totalEntries > 0,
        globalProgress = state.globalProgress, globalExpiring = state.globalExpiring,
        hideGlobalTimeout = appearance.hideGlobalTimeout,
        toolGroups = vaultToolGroups(actions, strings),
        add = actions.onAddEntry?.let { VaultScreenAction(strings.addEntry, invoke = it) },
        toolsLabel = strings.tools, closeToolsLabel = strings.closeTools,
        onTool = { key -> tools.firstOrNull { it.name == key }?.invoke(actions) },
        query = state.filter.query, searchHint = strings.searchHint,
        focusSearchOnStart = appearance.focusSearchOnStart, onQuery = actions.onQueryChange,
        tabs = state.categories.map { strings.categoryCount(it.category, it.count) to it.selected },
        onTab = { index -> state.categories.getOrNull(index)?.let { actions.onSelectCategory(it.category) } },
        tags = state.tags.map { strings.tagCount(it.name, it.count) to it.selected },
        onTag = { index -> state.tags.getOrNull(index)?.let {
            if (it.isUntagged) actions.onToggleUntagged() else actions.onToggleTag(it.name)
        } },
        tagRule = actions.onCycleTagRule?.let {
            VaultScreenAction(strings.tagRuleTitle(state.filter.tagFunctionality), strings.tagRuleDescription, it)
        },
        clearFilters = if (state.filter.hasTagFilter || state.filter.hasQuery)
            VaultScreenAction(strings.clearFilters, strings.clearFiltersDescription, actions.onClearFilters) else null,
        sortLabel = strings.sortAction,
        sortOptions = state.sortOptions.map { strings.sortTitle(it.mode) to it.selected },
        onSort = { index -> state.sortOptions.getOrNull(index)?.let { actions.onSelectSort(it.mode) } },
        emptyTitle = state.emptyTitle, emptyMessage = state.emptyDescription,
        emptyAction = if (!state.filter.hasQuery && !state.filter.hasTagFilter)
            actions.onAddEntry?.let { VaultScreenAction(addLabel, invoke = it) } else null,
        modifier = modifier, toast = toast, onDismissToast = onDismissToast, artwork = artwork,
        codeStrings = vaultCodeAreaStrings(strings)
    )
}

/** `12 entries` / `3 of 12` in the app bar — the rule is `VaultStrings.countLabel`, not a local one. */
private fun countLabel(state: VaultUiState, strings: VaultStrings): String =
    strings.countLabel(state.cards.size, state.totalEntries)
