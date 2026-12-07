package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fairuniversal.offlineotp.ui.theme.ForestPalette

/**
 * The unlocked vault page, assembled once for Android, desktop and iOS.
 *
 * The page used to exist twice. `ui/src/jvmHostMain`'s `VaultScreen` and `ui-foundation`'s
 * `PortableVaultScreen` both drew the same regions — app bar, global progress, tools, filter header,
 * empty state, card list — but with their own numbers and their own order of decisions: 16/10 where
 * the other used 12/8, a 16/10/10 filter header where the other used 12/6/8, the deep background
 * where the other used the lighter one, a centred empty state where the other left it at the top, and
 * two different list insets. Nothing compared them, so the same feature was two layouts.
 *
 * Every layout decision is here now: the background, the centring, the filter header's metrics and
 * the order of the header regions. A host supplies *content* through the slots and keeps every
 * feature it already had — the fallback top-bar actions, the tag-rule action, the sort strip, the
 * drag/reorder list, the card renderer, the toast — because a slot is content, not a decision about
 * where it goes or how far it is inset.
 *
 * Insets stay off the slots: the filter header owns its padding, so a host puts its chips in
 * [categories]/[tags] unpadded (`horizontalPaddingDp = 0`) instead of inventing a second inset, and
 * the list keeps [SharedVaultList]'s own default insets instead of passing its own.
 */
@Composable
fun SharedVaultPage(
    isEmpty: Boolean,
    empty: @Composable () -> Unit,
    list: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    topBar: (@Composable () -> Unit)? = null,
    progress: (@Composable () -> Unit)? = null,
    tools: (@Composable () -> Unit)? = null,
    search: (@Composable () -> Unit)? = null,
    categories: (@Composable () -> Unit)? = null,
    tags: (@Composable () -> Unit)? = null,
    sort: (@Composable () -> Unit)? = null,
    toast: String = "",
    onDismissToast: (() -> Unit)? = null
) {
    SharedVaultScaffold(
        isEmpty = isEmpty,
        modifier = modifier,
        backgroundColor = ForestPalette.backgroundDeep,
        centerEmpty = true,
        toast = toast,
        onDismissToast = onDismissToast,
        headerContent = {
            topBar?.invoke()
            progress?.invoke()
            tools?.invoke()
            if (search != null || categories != null || tags != null || sort != null) {
                SharedVaultFilterHeader(
                    horizontalPaddingDp = VAULT_PAGE_FILTER_HORIZONTAL_PADDING_DP,
                    verticalPaddingDp = VAULT_PAGE_FILTER_VERTICAL_PADDING_DP,
                    itemSpacingDp = VAULT_PAGE_FILTER_ITEM_SPACING_DP,
                    searchContent = search ?: {},
                    categoryContent = categories ?: {},
                    tagContent = tags,
                    sortContent = sort
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
        },
        emptyContent = empty,
        listContent = { list() }
    )
}

/**
 * A page slot that exists only when [show].
 *
 * A page draws nothing for a null slot, so a host that hides a region conditional on its state needs
 * the condition to produce a slot rather than a composable that draws nothing — otherwise the region's
 * space still appears in the header.
 *
 * Its only caller is [SharedVaultScreenRoot]: a host says what its state implies through a
 * [SharedVaultHeaderPolicy] and never gates a region itself, so no build can hide a region another
 * build draws without changing the policy every build reads.
 */
fun vaultPageSlot(show: Boolean, content: @Composable () -> Unit): (@Composable () -> Unit)? =
    if (show) content else null

/** The filter band's horizontal inset, identical on every build. */
const val VAULT_PAGE_FILTER_HORIZONTAL_PADDING_DP = 16

/** The filter band's vertical inset, identical on every build. */
const val VAULT_PAGE_FILTER_VERTICAL_PADDING_DP = 10

/** The gap between the filter band's regions, identical on every build. */
const val VAULT_PAGE_FILTER_ITEM_SPACING_DP = 10
