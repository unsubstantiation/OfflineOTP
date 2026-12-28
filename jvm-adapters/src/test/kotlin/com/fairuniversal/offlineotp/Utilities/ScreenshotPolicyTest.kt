package com.fairuniversal.offlineotp.Utilities

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One rule left: while the window is visible, screenshots are blocked unless the user allowed them.
 *
 * The app switcher half is not a policy decision any more — `Tools.applyAppSwitcherPolicy` releases
 * the flag for every pause — so there is nothing here to disagree about.
 */
class ScreenshotPolicyTest {
    @Test
    fun screenshotsStayBlockedWhileTheAppIsVisibleByDefault() {
        assertTrue(ScreenshotPolicy.secureWhileVisible(screenshotsEnabled = false))
    }

    @Test
    fun theScreenshotSettingIsTheOnlyWayToMakeTheWindowCapturable() {
        assertFalse(ScreenshotPolicy.secureWhileVisible(screenshotsEnabled = true))
    }
}
