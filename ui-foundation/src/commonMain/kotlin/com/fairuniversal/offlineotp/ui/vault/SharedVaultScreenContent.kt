package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.fairuniversal.offlineotp.ui.portable.PortableToolGroup
import com.fairuniversal.offlineotp.ui.theme.ForestPalette

/** A value/action boundary, not a host-supplied layout slot. Callbacks retain host authorization. */
class VaultScreenAction(val label: String, val description: String = label, val invoke: () -> Unit)

/** One application screen assembly for JVM and portable hosts. Adapters supply translated values,
 * capabilities and stable identities; only this common renderer chooses widgets and slot layout.
 */
@Composable
fun <T> SharedVaultScreenContent(
    cards: List<T>, key: (T) -> Long, filterKey: Any?,
    canMove: (T, Int) -> Boolean, onMove: (T, Int) -> Unit,
    cardContent: (T) -> com.fairuniversal.offlineotp.ui.portable.VaultCardContent,
    onCardCommand: (T, String) -> Unit,
    title: String, countLabel: String, lock: VaultScreenAction,
    fallbackActions: List<VaultScreenAction> = emptyList(),
    showControls: Boolean = true, hasEntries: Boolean,
    globalProgress: Float, globalExpiring: Boolean, hideGlobalTimeout: Boolean,
    toolGroups: List<PortableToolGroup>, add: VaultScreenAction?, toolsLabel: String, closeToolsLabel: String,
    onTool: (String) -> Unit, toolsDescription: String = toolsLabel,
    query: String, searchHint: String, focusSearchOnStart: Boolean, onQuery: (String) -> Unit,
    tabs: List<Pair<String, Boolean>>, onTab: (Int) -> Unit,
    tags: List<Pair<String, Boolean>>, onTag: (Int) -> Unit,
    tagRule: VaultScreenAction?, clearFilters: VaultScreenAction?,
    sortLabel: String, sortOptions: List<Pair<String, Boolean>>, onSort: (Int) -> Unit,
    emptyTitle: String, emptyMessage: String, emptyAction: VaultScreenAction?,
    modifier: Modifier = Modifier, toast: String = "", onDismissToast: (() -> Unit)? = null,
    artwork: VaultArtwork? = null, codeStrings: SharedCodeAreaStrings = SharedCodeAreaStrings()
) {
    SharedVaultScreenRoot(
        isEmpty = cards.isEmpty(),
        policy = SharedVaultHeaderPolicy.of(
            showControls = showControls, hasTools = toolGroups.isNotEmpty(), hasTags = tags.isNotEmpty(),
            hasSort = sortOptions.isNotEmpty(), hideGlobalTimeout = hideGlobalTimeout,
            hasEntries = hasEntries, globalProgress = globalProgress
        ),
        modifier = modifier, toast = toast, onDismissToast = onDismissToast,
        topBar = {
            SharedVaultTopBar(title = title, countLabel = countLabel, trailingActions = {
                if (toolGroups.isEmpty()) fallbackActions.forEach { action ->
                    ForestTextAction(action.label, onClick = action.invoke, contentDescription = action.description)
                }
                ForestTextAction(lock.label, onClick = lock.invoke, contentDescription = lock.description)
            })
        },
        progress = { SharedVaultGlobalProgressBar(progress = globalProgress, expiring = globalExpiring) },
        tools = {
            SharedVaultToolsBar(addLabel = add?.label.orEmpty(), onAdd = add?.invoke,
                toolsLabel = toolsLabel, closeLabel = closeToolsLabel, groups = toolGroups,
                onSelectTool = onTool, addContentDescription = add?.description.orEmpty(),
                toolsContentDescription = toolsDescription)
        },
        search = {
            SharedVaultSearchField(value = query, hint = searchHint, onValueChange = onQuery,
                focusOnStart = focusSearchOnStart)
        },
        categories = { SharedVaultCategoryBar(tabs = tabs, onSelect = onTab, horizontalPaddingDp = 0) },
        tags = {
            SharedVaultTagBar(chips = tags, onToggleChip = onTag, horizontalPaddingDp = 0,
                leadingContent = tagRule?.let { action -> {
                    ForestTextAction(action.label, onClick = action.invoke, color = ForestPalette.textSecondary,
                        contentDescription = action.description)
                } },
                trailingContent = clearFilters?.let { action -> {
                    ForestTextAction(action.label, onClick = action.invoke, color = ForestPalette.warning,
                        contentDescription = action.description)
                } })
        },
        sort = { SharedVaultSortBar(label = sortLabel, options = sortOptions, onSelect = onSort) },
        empty = {
            SharedVaultEmptyState(title = emptyTitle, description = emptyMessage,
                actionLabel = emptyAction?.label, actionDescription = emptyAction?.description.orEmpty(),
                onAction = emptyAction?.invoke)
        },
        list = {
            SharedVaultList(cards = cards, key = key, filterKey = filterKey, canMove = canMove, onMove = onMove) { card ->
                SharedVaultRenderedCard(cardContent(card), artwork, strings = codeStrings) { command ->
                    onCardCommand(card, command)
                }
            }
        }
    )
}
