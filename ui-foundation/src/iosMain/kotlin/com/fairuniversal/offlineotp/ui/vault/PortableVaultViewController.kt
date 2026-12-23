@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.ComposeUIViewController
import com.fairuniversal.offlineotp.ui.platform.SafeAreaPage
import com.fairuniversal.offlineotp.ui.portable.*
import platform.UIKit.UIViewController

/** Native vault actions. Every value here is re-checked by the host against its live session. */
interface PortableVaultActions {
    fun selectTab(position: Int)
    fun search(text: String)
    fun clearFilters()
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
    private var cardStrings by mutableStateOf(PortableCardStrings())
    private var pageLocale by mutableStateOf<String?>(null)
    private var screenStrings by mutableStateOf(PortableVaultScreenStrings())
    private var artwork by mutableStateOf<VaultArtwork?>(null)
    private val surfaces = PortableSurfaceStack()
    private val page get() = surfaces.page
    private val dialog get() = surfaces.dialog
    private val pageEpoch get() = surfaces.pageEpoch
    private val dialogEpoch get() = surfaces.dialogEpoch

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

    /** Each presentation owns its wording; configuring one vault cannot alter another. */
    fun updateWording(wording: VaultLocalizedWording, locale: String?) {
        if (!active) return
        pageLocale = locale
        cardStrings = wording.surface.card
        screenStrings = PortableVaultScreenWording.of(locale)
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
        surfaces.update(state)
    }

    /** Hide/revoke a session/background frame without making the reusable composition terminal. */
    fun clearFrame() {
        delivery.invalidate()
        vault = PortableVaultState.EMPTY
        surfaces.clear()
    }

    fun close() {
        active = false
        delivery.close()
        vault = PortableVaultState.EMPTY
        artwork = null
        surfaces.clear()
    }

    private fun invokeSurfaceAction(
        surfaceActions: PortableSurfaceActions,
        key: String,
        slot: PortableSurfaceSlot = PortableSurfaceSlot.DIALOG
    ): String? {
        val origin = surfaces.ticket(slot)
        val failure = try {
            surfaceActions.action(key)
        } catch (_: Exception) {
            "The action could not be completed. Nothing was changed."
        }
        // A refusal belongs to the surface that asked, not to whichever one is on top.
        if (active && failure != null) surfaces.reportFailure(origin, failure)
        return failure
    }

    fun viewController(
        vaultActions: PortableVaultActions,
        surfaceActions: PortableSurfaceActions
    ): UIViewController = ComposeUIViewController {
        if (active) {
            val ticket = frameTicket
            fun current() = active && delivery.current(ticket)
            val openPage = page
            val openDialog = dialog
            val pageRequest = openPage?.let {
                val epoch = pageEpoch
                fun pageCurrent() = active && epoch == pageEpoch && page?.key == openPage.key
                val guarded = object : PortableSurfaceActions {
                    override fun change(key: String, value: String) { if (pageCurrent()) surfaceActions.change(key, value) }
                    override fun action(key: String): String? = if (pageCurrent()) surfaceActions.action(key) else "Reopen this page."
                }
                PortablePageRequest(openPage, locale = pageLocale,
                    onAction = { key -> if (pageCurrent()) invokeSurfaceAction(guarded, key, PortableSurfaceSlot.PAGE) })
            }
            val dialogRequest = openDialog?.let {
                val epoch = dialogEpoch
                fun dialogCurrent() = active && epoch == dialogEpoch && dialog?.key == openDialog.key
                val guarded = object : PortableSurfaceActions {
                    override fun change(key: String, value: String) { if (dialogCurrent()) surfaceActions.change(key, value) }
                    override fun action(key: String): String? = if (dialogCurrent()) surfaceActions.action(key) else "Reopen this dialog."
                }
                PortableDialogRequest(
                    state = openDialog,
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
            OfflineOtpWorkspace(
                showPage = pageRequest != null,
                page = { SafeAreaPage { PortableSurfaceLayersContent(pageRequest, null) } },
                overlays = { PortableSurfaceLayersContent(null, dialogRequest) }
            ) {
                SafeAreaPage {
                    PortableVaultScreen(
                        state = vault,
                        onTab = { position -> if (current()) vaultActions.selectTab(position) },
                        onQuery = { text -> if (current()) vaultActions.search(text) },

                        onClearFilters = { if (current()) vaultActions.clearFilters() },
                        onTool = { action -> if (current()) vaultActions.tool(action) },
                        onCard = { index, action -> if (current()) vaultActions.card(index, action) },
                        onDismissToast = { if (current()) vaultActions.tool("dismissToast") },
                        cardLayout = cardLayout,
                        artwork = artwork,
                        strings = screenStrings, cardStrings = cardStrings
                    )
                }
            }
        }
    }
}
