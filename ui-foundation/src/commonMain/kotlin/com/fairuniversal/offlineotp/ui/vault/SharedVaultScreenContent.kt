package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
    title: String, lock: VaultScreenAction,
    fallbackActions: List<VaultScreenAction> = emptyList(),
    hasEntries: Boolean,
    globalProgress: Float, globalExpiring: Boolean, hideGlobalTimeout: Boolean,
    toolGroups: List<PortableToolGroup>, add: VaultScreenAction?, toolsLabel: String, closeToolsLabel: String,
    onTool: (String) -> Unit, toolsDescription: String = toolsLabel,
    query: String, searchHint: String, focusSearchOnStart: Boolean, onQuery: (String) -> Unit,
    tabs: List<Pair<String, Boolean>>, onTab: (Int) -> Unit,
    clearFilters: VaultScreenAction?,
    emptyTitle: String, emptyMessage: String, emptyAction: VaultScreenAction?,
    reorder: SharedReorderStrings? = null,
    modifier: Modifier = Modifier, toast: String = "", onDismissToast: (() -> Unit)? = null,
    artwork: VaultArtwork? = null, codeStrings: SharedCodeAreaStrings = SharedCodeAreaWording.of()
) {
    // The tools are the header's overflow now, so the open state belongs to this screen and not to a
    // band that used to sit under it.
    var toolsOpen by remember { mutableStateOf(false) }
    val menuGroups = remember(toolGroups) { toolGroups.filter { it.items.isNotEmpty() } }
    // The dialog is the screen's own overlay, layered over the page inside one box: it needs the
    // vault's bounds for its scrim, and it must sit above the page's feedback banner.
    Box(modifier = modifier.fillMaxSize()) {
        SharedVaultScreenRoot(
            isEmpty = cards.isEmpty(),
            policy = SharedVaultHeaderPolicy.of(
                hideGlobalTimeout = hideGlobalTimeout,
                hasEntries = hasEntries, globalProgress = globalProgress
            ),
            toast = toast, onDismissToast = onDismissToast,
            topBar = {
                SharedVaultTopBar(title = title, trailingActions = {
                    if (menuGroups.isEmpty()) fallbackActions.forEach { action ->
                        ForestTextAction(action.label, onClick = action.invoke, contentDescription = action.description)
                    }
                    ForestTextAction(lock.label, onClick = lock.invoke, contentDescription = lock.description)
                    add?.let { action ->
                        SharedVaultHeaderIconAction(description = action.description, onClick = action.invoke,
                            glyph = SharedVaultHeaderGlyph.ADD)
                    }
                    if (menuGroups.isNotEmpty()) {
                        SharedVaultHeaderIconAction(description = toolsDescription, onClick = { toolsOpen = true },
                            glyph = SharedVaultHeaderGlyph.OVERFLOW)
                    }
                })
            },
            progress = { SharedVaultGlobalProgressBar(progress = globalProgress, expiring = globalExpiring) },
            search = {
                SharedVaultSearchField(value = query, hint = searchHint, onValueChange = onQuery,
                    focusOnStart = focusSearchOnStart)
                clearFilters?.let { action ->
                    ForestTextAction(action.label, onClick = action.invoke, color = ForestPalette.warning,
                        contentDescription = action.description)
                }
            },
            categories = { SharedVaultCategoryBar(tabs = tabs, onSelect = onTab, horizontalPaddingDp = 0) },
            empty = {
                SharedVaultEmptyState(title = emptyTitle, description = emptyMessage,
                    actionLabel = emptyAction?.label, actionDescription = emptyAction?.description.orEmpty(),
                    onAction = emptyAction?.invoke)
            },
            list = {
                SharedVaultList(cards = cards, key = key, filterKey = filterKey, canMove = canMove, onMove = onMove,
                    reorder = reorder) { card ->
                    SharedVaultRenderedCard(cardContent(card), artwork, strings = codeStrings) { command ->
                        onCardCommand(card, command)
                    }
                }
            }
        )
        if (toolsOpen && menuGroups.isNotEmpty()) {
            SharedVaultToolsDialog(
                title = toolsLabel,
                groups = menuGroups,
                closeLabel = closeToolsLabel,
                onSelectTool = { pageKey -> toolsOpen = false; onTool(pageKey) },
                onDismiss = { toolsOpen = false }
            )
        }
    }
}
