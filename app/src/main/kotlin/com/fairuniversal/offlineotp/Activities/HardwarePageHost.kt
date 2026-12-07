package com.fairuniversal.offlineotp.Activities

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.ui.host.HardwareKeysComposeView

/**
 * The hardware page, drawn over the vault frame instead of in a window of its own.
 *
 * The page itself was already the contract's; what kept it out of the frame was that the activity
 * showing it also owned the readers and the confirmations. `HardwarePageController` owns those now,
 * so a host only has to put the shared view over the frame's content, hand the controller the page,
 * and forward the four lifecycle events the page cares about.
 *
 * The container is the activity's content view rather than the vault's `cardList`:
 * `publishComposeVault` clears that container whenever the session generation or the appearance
 * changes, which would take an open page down with it.
 */
class HardwarePageHost(
    private val activity: Activity,
    private val container: ViewGroup,
    private val settingsProvider: () -> Settings?
) : VaultPageHost {
    private var controller: HardwarePageController? = null
    private var page: HardwareKeysComposeView? = null

    /** Whether the page is on screen; a second open must not stack another copy of it. */
    override val isOpen: Boolean get() = page != null

    /**
     * Opens the page on [action], or on the page itself when it is null. The controller re-reads
     * the session each time, so nothing about the key is cached between opens.
     */
    fun open(action: String? = null) {
        val current = page
        if (current != null) {
            if (action != null) controller?.openShortcut(action)
            return
        }
        if (VaultSession.getKey() == null || activity.isFinishing()) return
        val opened = HardwarePageController(activity, settingsProvider, VaultSession.generation())
        val view = HardwareKeysComposeView(activity) { key, typedPassword ->
            controller?.dispatch(key, typedPassword) ?: typedPassword.fill('\u0000')
        }
        if (settingsProvider()?.getBlockAccessibility() == true)
            view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS)
        container.addView(view, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        controller = opened
        page = view
        opened.attach(view)
        if (action != null) opened.openShortcut(action)
    }

    fun resume() { controller?.resume() }

    fun pause() { controller?.pause() }

    /** No operation continues once the frame leaves the screen. */
    fun stop() { controller?.stop() }

    fun locked() { controller?.locked() }

    /** Takes the page down and releases its PIN buffers, its dialogs and its reader. */
    override fun close() {
        val view = page ?: return
        page = null
        controller?.close()
        controller = null
        container.removeView(view)
    }
}
