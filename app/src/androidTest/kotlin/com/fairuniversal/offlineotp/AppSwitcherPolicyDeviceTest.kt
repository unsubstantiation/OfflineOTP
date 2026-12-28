/*
 * Copyright (c) 2026 unsubstantiation (fairuniversal.com)
 *
 * The app switcher always keeps its preview. Android's single FLAG_SECURE hides the recents
 * thumbnail and blocks screenshots alike, so the app releases the flag while it is paused and
 * re-arms it only for the time the window is visible. Blanking the preview used to be a second
 * setting; it is gone, and the last test holds that no stored value can bring it back. These tests
 * drive the real lifecycle of a window that applies the shared policy and read the flag back from
 * the platform.
 */
package com.fairuniversal.offlineotp

import android.content.Context
import android.view.WindowManager
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import com.fairuniversal.offlineotp.Activities.IntroScreenActivity

@RunWith(AndroidJUnit4::class)
class AppSwitcherPolicyDeviceTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun IntroScreenActivity.isSecure(): Boolean =
        (getWindow().attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0

    @Test
    fun thePreviewIsKeptOnceTheWindowIsPaused() {
        DeviceTestSupport.freshPreferences(context)
        ActivityScenario.launch(IntroScreenActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertTrue("screenshots must stay blocked while the window is visible",
                    activity.isSecure())
            }
            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.onActivity { activity ->
                assertFalse("the app switcher keeps its preview", activity.isSecure())
            }
        }
    }

    @Test
    fun allowingScreenshotsKeepsTheWindowCapturableInEveryPhase() {
        val preferences = DeviceTestSupport.freshPreferences(context)
        preferences.edit()
            .putBoolean(context.getString(R.string.settings_key_enable_screenshot), true)
            .commit()
        ActivityScenario.launch(IntroScreenActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertFalse("an allowed screenshot must not be blocked while visible",
                    activity.isSecure())
            }
            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.onActivity { activity ->
                assertFalse("an allowed screenshot must not be blocked while paused",
                    activity.isSecure())
            }
        }
    }

    @Test
    fun aStoredValueForTheRetiredSettingCannotBlankThePreview() {
        // The preference a previous build wrote is inert: nothing reads it any more.
        val preferences = DeviceTestSupport.freshPreferences(context)
        assertTrue("the stale preference could not be stored",
            preferences.edit().putBoolean("pref_hide_in_app_switcher", true).commit())
        assertTrue("the stale preference was not stored",
            preferences.getBoolean("pref_hide_in_app_switcher", false))
        ActivityScenario.launch(IntroScreenActivity::class.java).use { scenario ->
            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.onActivity { activity ->
                assertFalse("a retired preference blanked the preview", activity.isSecure())
            }
        }
    }
}
