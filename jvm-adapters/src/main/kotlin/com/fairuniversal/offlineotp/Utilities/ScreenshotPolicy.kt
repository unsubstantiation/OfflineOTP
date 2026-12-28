package com.fairuniversal.offlineotp.Utilities

/**
 * Window `FLAG_SECURE` policy for the foreground: whether the app can be photographed while it is on
 * screen.
 *
 * Android has a single flag for both screenshots and the app switcher thumbnail, and the two
 * settings that shared it disagreed in practice: blocking screenshots is a choice about this app,
 * while blanking the preview hid the app in the place people switch back to it from. The preview is
 * no longer a setting at all — the flag is released for every pause, so the switcher always shows the
 * last screen — and what is left is one rule for the time the vault is visible.
 *
 * `Tools` applies this to a window; this object only decides, which keeps the rule unit-testable
 * without Android.
 */
object ScreenshotPolicy {
    /**
     * Whether the window is secured while the app is in the foreground (and can be photographed).
     * Blocking by default is the app's long-standing behaviour; the screenshot setting turns it off.
     */
    @JvmStatic
    fun secureWhileVisible(screenshotsEnabled: Boolean): Boolean = !screenshotsEnabled
}
