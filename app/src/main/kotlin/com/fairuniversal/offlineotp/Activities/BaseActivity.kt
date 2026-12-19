/*
 * Copyright (C) 2017-2020 Jakob Nixdorf
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package com.fairuniversal.offlineotp.Activities

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent

import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.SessionLockReason
import com.fairuniversal.offlineotp.Utilities.Tools
import com.fairuniversal.offlineotp.Utilities.VaultSession

/** Base activity that handles screen-off locking, session-lock callbacks, and obscured-touch filtering. */
abstract class BaseActivity : ThemedActivity() {
    private var screenOffReceiver: ScreenOffReceiver? = null
    private val lockListener = Runnable { runOnUiThread { onVaultLocked() } }
    private var broadcastReceivedCallback: BroadcastReceivedCallback? = null
    private val inactivityHandler: Handler = Handler(Looper.getMainLooper())
    private val inactivityLockTask = Runnable {
        if (requiresVaultSession() && VaultSession.getKey() != null) {
            VaultSession.lock(SessionLockReason.AUTHENTICATION)
        }
    }

    /**
     * A shared dialog on top of this screen takes the back press before the screen does.
     *
     * The shared dialog frame draws its own scrim and card inside this window rather than opening a
     * Material dialog window, so back reaches the Activity where it used to stop. Subclasses that
     * override this must ask [dismissComposeDialogOnBack] first, or their own back behaviour would
     * run underneath a dialog that is still covering the screen.
     */
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (dismissComposeDialogOnBack()) return
        super.onBackPressed()
    }

    private fun rearmSessionInactivityTimer() {
        inactivityHandler.removeCallbacks(inactivityLockTask)
        if (!requiresVaultSession() || VaultSession.getKey() == null) return
        val delayMillis = try {
            val current = settings ?: return
            if (current.getAuthMethod() == Constants.AuthMethod.NONE || !current.getAuthInactivity()) 0L
            else 1000L * current.getAuthInactivityDelay()
        } catch (_: RuntimeException) {
            0L
        }
        if (delayMillis > 0L) {
            inactivityHandler.postDelayed(inactivityLockTask, delayMillis)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Settings, backup and about share this base. The main list and the unlock screen used
        // to be the only windows that honoured "block screenshots", so a password dialog on
        // those other screens was still captured in the recents thumbnail.
        applyScreenshotPolicyForForeground()

        VaultSession.addLockListener(lockListener)
        val receiver = ScreenOffReceiver()
        screenOffReceiver = receiver
        registerReceiver(receiver, receiver.filter)
    }

    override fun onDestroy() {
        inactivityHandler.removeCallbacks(inactivityLockTask)
        VaultSession.removeLockListener(lockListener)
        screenOffReceiver?.let { unregisterReceiver(it) }
        super.onDestroy()
    }

    /** Lets the activity react when the screen is turned off. */
    public fun setBroadcastCallback(cb: BroadcastReceivedCallback?) {
        broadcastReceivedCallback = cb
    }

    /** Locks the vault (if configured), notifies the callback, and finishes the activity on screen off. */
    inner class ScreenOffReceiver : BroadcastReceiver() {
        /** The filter this receiver is registered with. */
        var filter: IntentFilter = IntentFilter(Intent.ACTION_SCREEN_OFF)

        override fun onReceive(context: Context, intent: Intent?) {
            if (intent != null && Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                if (settings!!.getRelockOnScreenOff()) VaultSession.lock(SessionLockReason.SCREEN_OFF)
                broadcastReceivedCallback?.onReceivedScreenOff()
                if (shouldDestroyOnScreenOff()) finish()
            }
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        var obscured = MotionEvent.FLAG_WINDOW_IS_OBSCURED
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            obscured = obscured or MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED
        }
        return (event.getFlags() and obscured) == 0 && super.dispatchTouchEvent(event)
    }

    protected open fun requiresVaultSession(): Boolean = false

    protected open fun onVaultLocked() {
        finish()
    }

    public override fun onUserInteraction() {
        super.onUserInteraction()
        rearmSessionInactivityTimer()
    }

    /**
     * A hovering pointer or scroll wheel reaches the activity as a generic motion event and never
     * through [dispatchTouchEvent], so a desktop-style user could scroll the vault and be locked
     * out mid-gesture. Rearm here the way the desktop AWT listener and the iOS event window do.
     */
    public override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        rearmSessionInactivityTimer()
        return super.onGenericMotionEvent(event)
    }

    public override fun onResume() {
        super.onResume()
        // Coming back from the background re-arms screenshot blocking; the pause below may have
        // released it so the app switcher could show a preview.
        applyScreenshotPolicyForForeground()
        if (requiresVaultSession() && VaultSession.getKey() == null) {
            finish()
            return
        }
        rearmSessionInactivityTimer()
    }

    public override fun onPause() {
        inactivityHandler.removeCallbacks(inactivityLockTask)
        // The system records the app switcher preview as the activity pauses, so the policy for a
        // background window has to be in place before the pause completes.
        Tools.applyAppSwitcherPolicy(getWindow(),
            settings?.getScreenshotsEnabled() == true, hidesAppSwitcherPreview())
        super.onPause()
    }

    /** Screenshots are blocked on this window unless the special-feature setting allows them. */
    protected fun applyScreenshotPolicyForForeground() {
        Tools.applyScreenshotPolicy(getWindow(), settings?.getScreenshotsEnabled() == true)
    }

    /**
     * Whether the app switcher must show a blank card for this window. Off by default: the user
     * opts in through Settings. A screen that shows something more sensitive than the vault, such
     * as the live camera feed of the QR scanner, overrides it to always stay blank.
     */
    protected open fun hidesAppSwitcherPreview(): Boolean =
        settings?.getHideInAppSwitcher() == true

    /** True if this activity should be closed when the screen turns off. */
    protected open fun shouldDestroyOnScreenOff(): Boolean = true

    /** Callback invoked when the screen turns off. */
    fun interface BroadcastReceivedCallback {
        fun onReceivedScreenOff()
    }
}
