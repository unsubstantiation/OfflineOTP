@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.ComposeUIViewController
import com.fairuniversal.offlineotp.ui.portable.*
import com.fairuniversal.offlineotp.ui.theme.ForestTheme
import platform.UIKit.UIViewController

/**
 * The surfaces that are pages rather than dialogs.
 *
 * Settings and backups are a whole screen on Android and the desktop, and they are the same screen
 * here now: the shared page composable, with the shared Back row, rather than a sheet that redrew
 * their sections. A dialog opened from one of these pages stays over the page.
 */
private val PAGE_SURFACE_KEYS = setOf(VaultSurfaceKeys.SETTINGS, VaultSurfaceKeys.BACKUPS)

/** Which shared surface a refusal came from, so its message lands on that surface. */
private enum class SurfaceSlot { PAGE, DIALOG }

/** Native vault actions. Every value here is re-checked by the host against its live session. */
interface PortableVaultActions {
    fun selectTab(position: Int)
    fun search(text: String)
    fun toggleTag(tag: String)
    fun clearTags()
    fun toggleTagRule()
    fun tool(action: String)
    fun card(index: Int, action: String)
}

/**
 * The main-thread bridge for the whole unlocked iOS UI, including its dialogs. One Compose
 * composition owns the screen; native UIKit adapters own only file/camera pickers and Keychain I/O.
 */
class PortableVaultPresentation {
    private var active by mutableStateOf(true)
    private val delivery = VaultFrameDelivery()
    private var frameTicket by mutableStateOf(0L)
    private var vault by mutableStateOf(PortableVaultState.EMPTY)
    private var cardLayout by mutableStateOf(PortableCardLayout.DEFAULT)
    private var artwork by mutableStateOf<VaultArtwork?>(null)
    /**
     * The page on this build, and the dialog over it.
     *
     * Settings and backups are pages, not sheets: Android and the desktop draw
     * `SharedVaultToolsScreen` inside their own frame and iOS draws the same composable here, so the
     * three builds show one page rather than two pages and a dialog that copied their rows. Keeping
     * the page in its own slot is what lets a dialog opened from it — About, auto-lock, the hardware
     * pages — close back onto the page instead of onto the vault, which is what the other two builds
     * do and what a sheet could not express.
     */
    private var page by mutableStateOf<PortableSurfaceState?>(null)
    private var pageEpoch by mutableStateOf(0)
    private var dialog by mutableStateOf<PortableSurfaceState?>(null)
    private var dialogEpoch by mutableStateOf(0)

    /** Registers a read-only bundle XML loader for shared `thumb_*.xml` vector artwork. */
    fun registerArtworkXmlLoader(loader: (String) -> String?) {
        artwork = BundledVectorVaultArtwork(loader)
    }

    /** Replaces the frame without replacing the composition. */
    fun updateVault(state: PortableVaultState) {
        if (!active) return
        frameTicket = delivery.publish()
        vault = state
    }

    /** Updates the Compose vault card density/layout (`DEFAULT`, `COMPACT`, or `FULL`). */
    fun updateCardLayout(layout: String) {
        if (!active) return
        cardLayout = PortableCardLayout.values().firstOrNull { it.name == layout } ?: PortableCardLayout.DEFAULT
    }

    /**
     * Opens or replaces the visible page or dialog. A null state closes the one on top.
     *
     * A page key replaces the page and clears any dialog over it; any other key is a dialog, which
     * leaves the page in place. A null state while a dialog is open is the dialog closing: the page it
     * covered stays, exactly as it does on Android and the desktop. A null state with no dialog open
     * closes the page, which is the page's own Back row.
     */
    fun updateSurface(state: PortableSurfaceState?) {
        if (!active) return
        when {
            state == null && dialog != null -> dialog = null
            state == null -> { page = null; dialog = null }
            state.key in PAGE_SURFACE_KEYS -> {
                if (state.key != page?.key) pageEpoch++
                page = state.keepingMessage(from = page)
                dialog = null
            }
            else -> {
                if (state.key != dialog?.key) dialogEpoch++
                dialog = state.keepingMessage(from = dialog)
            }
        }
    }

    /**
     * The host rebuilds its frame every second; a validation message from the last action must
     * survive that rebuild until the draft changes or the surface closes.
     */
    private fun PortableSurfaceState.keepingMessage(from: PortableSurfaceState?): PortableSurfaceState =
        if (from?.key == key && message.isEmpty()) copy(message = from.message) else this

    /** Hide/revoke a session/background frame without making the reusable composition terminal. */
    fun clearFrame() {
        delivery.invalidate()
        vault = PortableVaultState.EMPTY
        page = null
        dialog = null
        pageEpoch++
        dialogEpoch++
    }

    fun close() {
        active = false
        delivery.close()
        vault = PortableVaultState.EMPTY
        artwork = null
        page = null
        dialog = null
        pageEpoch++
        dialogEpoch++
    }

    private fun invokeSurfaceAction(
        surfaceActions: PortableSurfaceActions,
        key: String,
        slot: SurfaceSlot = SurfaceSlot.DIALOG
    ): String? {
        val failure = try {
            surfaceActions.action(key)
        } catch (_: Exception) {
            "The action could not be completed. Nothing was changed."
        }
        // A refusal belongs to the surface that asked, not to whichever one is on top.
        if (active && failure != null) {
            when (slot) {
                SurfaceSlot.PAGE -> page = page?.copy(message = failure)
                SurfaceSlot.DIALOG -> dialog = dialog?.copy(message = failure)
            }
        }
        return failure
    }

    fun viewController(
        vaultActions: PortableVaultActions,
        surfaceActions: PortableSurfaceActions
    ): UIViewController = ComposeUIViewController {
        ForestTheme {
            if (active) {
                val ticket = frameTicket
                fun current() = active && delivery.current(ticket)
                PortableVaultScreen(
                    state = vault,
                    onTab = { position -> if (current()) vaultActions.selectTab(position) },
                    onQuery = { text -> if (current()) vaultActions.search(text) },
                    onTag = { tag -> if (current()) vaultActions.toggleTag(tag) },
                    onClearTags = { if (current()) vaultActions.clearTags() },
                    onTool = { action -> if (current()) vaultActions.tool(action) },
                    onCard = { index, action -> if (current()) vaultActions.card(index, action) },
                    onDismissToast = { if (current()) vaultActions.tool("dismissToast") },
                    cardLayout = cardLayout,
                    artwork = artwork
                )
                val openPage = page
                val openDialog = dialog
                if (openPage != null || openDialog != null) {
                    Box(Modifier.fillMaxSize()) {
                        if (openPage != null) {
                            val epoch = pageEpoch
                            fun pageCurrent() = active && epoch == pageEpoch && page?.key == openPage.key
                            val guarded = object : PortableSurfaceActions {
                                override fun change(key: String, value: String) { if (pageCurrent()) surfaceActions.change(key, value) }
                                override fun action(key: String): String? = if (pageCurrent()) surfaceActions.action(key) else "Reopen this page."
                            }
                            // The same page composable Android and the desktop draw in their frames.
                            SharedVaultToolsScreen(
                                title = openPage.title,
                                description = sharedToolsDescription(openPage.key),
                                groups = openPage.asToolGroups(),
                                warning = openPage.message,
                                busy = openPage.busy,
                                onSelectTool = { key -> if (pageCurrent()) invokeSurfaceAction(guarded, key, SurfaceSlot.PAGE) },
                                onBack = { if (pageCurrent()) invokeSurfaceAction(guarded, "dismiss", SurfaceSlot.PAGE) }
                            )
                        }
                        if (openDialog != null) {
                            val epoch = dialogEpoch
                            fun dialogCurrent() = active && epoch == dialogEpoch && dialog?.key == openDialog.key
                            val guarded = object : PortableSurfaceActions {
                                override fun change(key: String, value: String) { if (dialogCurrent()) surfaceActions.change(key, value) }
                                override fun action(key: String): String? = if (dialogCurrent()) surfaceActions.action(key) else "Reopen this dialog."
                            }
                            RenderSharedSurface(
                                dialog = openDialog,
                                platformName = "iOS",
                                libraries = AboutLibraries.ios,
                                strings = PortableSurfaceRendererStrings.Ios,
                                dialogKey = "${openDialog.key}:$dialogEpoch",
                                artwork = artwork,
                                surfaceActions = guarded,
                                onAction = { key -> if (dialogCurrent()) invokeSurfaceAction(guarded, key) else "Reopen this dialog." },
                                onDismiss = { if (dialogCurrent()) invokeSurfaceAction(guarded, "dismiss") }
                            )
                        }
                    }
                }
            }
        }
    }
}
