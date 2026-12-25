package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * What the unlocked vault's header shows, decided once for every build.
 *
 * `VaultScreen` (Android and desktop) and `PortableVaultScreen` (iOS) each decided this themselves,
 * and the answers differed in ways no platform asked for. The data rules (a band with nothing in it
 * is not drawn, progress needs entries and a running total and no hidden timeout) live here and
 * nowhere else. A host can only supply the inputs.
 */
data class SharedVaultHeaderPolicy(
    val showProgress: Boolean = false,
    val showTools: Boolean = true
) {
    companion object {
        /**
         * @param hasTools whether this host has a tools bar to draw at all
         * @param hideGlobalTimeout the host's preference to hide the global countdown
         * @param hasEntries whether the vault holds anything to count down for
         * @param globalProgress the countdown's fraction, 0 when it must not be drawn
         */
        fun of(
            hasTools: Boolean = true,
            hideGlobalTimeout: Boolean = false,
            hasEntries: Boolean = true,
            globalProgress: Float = 0f
        ): SharedVaultHeaderPolicy = SharedVaultHeaderPolicy(
            showProgress = !hideGlobalTimeout && hasEntries && globalProgress > 0f,
            showTools = hasTools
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
    empty: @Composable () -> Unit,
    list: @Composable () -> Unit
) {
    SharedVaultPage(
        isEmpty = isEmpty,
        modifier = modifier,
        toast = toast,
        onDismissToast = onDismissToast,
        topBar = topBar,
        progress = vaultPageSlot(policy.showProgress, progress),
        tools = vaultPageSlot(policy.showTools, tools),
        search = search,
        categories = categories,
        empty = empty,
        list = list
    )
}
