package com.fairuniversal.offlineotp.Utilities

import android.content.Context
import android.content.res.Resources
import android.view.Window
import android.view.WindowManager


import java.util.Calendar
import java.util.Locale

/** Small helpers for theming, token formatting and the clipboard. */
object Tools {
    @JvmStatic fun getSystemLocale(): Locale {
        return Resources.getSystem().configuration.locales[0]
    }

    /** Formats the token with leading zeros (without grouping separators). */
    @JvmStatic
    fun formatTokenString(token: Int, digits: Int): String = TokenFormat.formatTokenString(token, digits)

    /** The current date/time in the format used for backup file names. */
    @JvmStatic fun getDateTimeString(): String =
        BackupFileNames.timestamp(Calendar.getInstance().time)

    /**
     * Applies the policy for a window that is (about to be) on screen: screenshots are blocked
     * unless the user has explicitly enabled them.
     */
    @JvmStatic fun applyScreenshotPolicy(window: Window, screenshotsEnabled: Boolean) {
        setSecure(window, ScreenshotPolicy.secureWhileVisible(screenshotsEnabled))
    }

    /**
     * Applies the policy for a window that is leaving the foreground, which is when the system
     * records the app switcher preview. The preview is kept unless the user opted into hiding it
     * (`ScreenshotPolicy.secureWhileBackgrounded`).
     */
    @JvmStatic fun applyAppSwitcherPolicy(
        window: Window,
        screenshotsEnabled: Boolean,
        hideInAppSwitcher: Boolean
    ) {
        setSecure(window, ScreenshotPolicy.secureWhileBackgrounded(screenshotsEnabled, hideInAppSwitcher))
    }

    /** `FLAG_SECURE` is the only switch Android offers for both screenshots and the switcher. */
    @JvmStatic fun setSecure(window: Window, secure: Boolean) {
        if (secure)
            window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        else
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    /**
     * Copies through the process clipboard lease, so a copied secret is scrubbed after the shared
     * [ExpiringClipboard.DEFAULT_TIMEOUT_MILLIS] instead of staying on the clipboard until the user
     * copies something else. The lease marks the clip sensitive; callers own shared feedback.
     */
    @JvmStatic fun copyToClipboard(context: Context, text: String) {
        ClipboardLease.of(context).copy(text)
    }
}
