package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * What the unlocked vault's header shows, decided once for every build.
 *
 * `VaultScreen` (Android and desktop) and `PortableVaultScreen` (iOS) each decided this themselves,
 * and they decided differently: the desktop hid the whole header, the tools, the search field, the
 * tabs and the sort strip behind its "show controls" preference, while the iPhone always drew them;
 * the desktop's progress bar obeyed the same preference and the iPhone's did not; the top bar was
 * hidden with the controls on one build and never on the other. None of those is a platform
 * difference — they are the same question answered in two files.
 *
 * The answer is a value now, so a guard can state it and a host can only supply the inputs.
 */
data class SharedVaultHeaderPolicy(
    val showTopBar: Boolean = true,
    val showProgress: Boolean = false,
    val showTools: Boolean = true,
    val showSearch: Boolean = true,
    val showCategories: Boolean = true,
    val showTags: Boolean = true,
    val showSort: Boolean = true
) {
    companion object {
        /**
         * @param showControls the host's "show controls" preference (the desktop has one)
         * @param hasTools whether this host has a tools bar to draw at all
         * @param hasTags whether the frame carries any tag chip
         * @param hasSort whether this host has any sort option to offer
         * @param hideGlobalTimeout the host's preference to hide the global countdown
         * @param hasEntries whether the vault holds anything to count down for
         * @param globalProgress the countdown's fraction, 0 when it must not be drawn
         * @param progressFollowsControls iPhone keeps its progress bar while its controls are hidden
         * @param topBarFollowsControls the desktop hides its top bar with the controls
         */
        fun of(
            showControls: Boolean = true,
            hasTools: Boolean = true,
            hasTags: Boolean = false,
            hasSort: Boolean = true,
            hideGlobalTimeout: Boolean = false,
            hasEntries: Boolean = true,
            globalProgress: Float = 0f,
            progressFollowsControls: Boolean = true,
            topBarFollowsControls: Boolean = true
        ): SharedVaultHeaderPolicy = SharedVaultHeaderPolicy(
            showTopBar = showControls || !topBarFollowsControls,
            showProgress = (showControls || !progressFollowsControls) &&
                !hideGlobalTimeout && hasEntries && globalProgress > 0f,
            showTools = showControls && hasTools,
            showSearch = showControls,
            showCategories = showControls,
            showTags = showControls && hasTags,
            showSort = showControls && hasSort
        )
    }
}

/**
 * The unlocked vault screen, assembled once: the page's frame, the header regions in their order, and
 * the decision about which of them exist.
 *
 * A host fills every slot with the Composables its build owns — the top bar's actions, the tools bar,
 * the filter controls, the empty state, the card renderer — and says what its state implies through
 * [policy]. Nothing here draws a control or knows a word.
 */
@Composable
fun SharedVaultScreenRoot(
    isEmpty: Boolean,
    policy: SharedVaultHeaderPolicy,
    modifier: Modifier = Modifier,
    toast: String = "",
    onDismissToast: (() -> Unit)? = null,
    topBar: @Composable () -> Unit,
    progress: @Composable () -> Unit,
    tools: @Composable () -> Unit,
    search: @Composable () -> Unit,
    categories: @Composable () -> Unit,
    tags: @Composable () -> Unit,
    sort: @Composable () -> Unit,
    empty: @Composable () -> Unit,
    list: @Composable () -> Unit
) {
    SharedVaultPage(
        isEmpty = isEmpty,
        modifier = modifier,
        toast = toast,
        onDismissToast = onDismissToast,
        topBar = vaultPageSlot(policy.showTopBar, topBar),
        progress = vaultPageSlot(policy.showProgress, progress),
        tools = vaultPageSlot(policy.showTools, tools),
        search = vaultPageSlot(policy.showSearch, search),
        categories = vaultPageSlot(policy.showCategories, categories),
        tags = vaultPageSlot(policy.showTags, tags),
        sort = vaultPageSlot(policy.showSort, sort),
        empty = empty,
        list = list
    )
}
