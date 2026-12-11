/*
 * Copyright (c) 2026 unsubstantiation (fairuniversal.com)
 *
 * Reachability smoke tests for the andOTP crash reports (#873 Settings, #932 Settings tap, and
 * #948 backup). They assert that the activities come up under the current theme/configuration
 * and survive recreation; picker/provider behavior still needs device-specific checks. About is
 * not here because it is a page inside the vault frame now, covered by the sandbox checks.
 */
package com.fairuniversal.offlineotp

import android.content.Context
import android.widget.ListView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import com.fairuniversal.offlineotp.Activities.BackupActivity
import com.fairuniversal.offlineotp.Activities.SettingsActivity
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.SessionCommandResult
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.VaultSession
import javax.crypto.spec.SecretKeySpec

@RunWith(AndroidJUnit4::class)
class ActivityReachabilityDeviceTest {
    @Test
    fun backupScreenLaunchesAndSurvivesRecreation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        DeviceTestSupport.freshPreferences(context)

        val generation = VaultSession.beginUnlock().generation
        val key = SecretKeySpec(ByteArray(32) { 0x5a }, "AES")
        assertTrue(VaultSession.activate(key, generation) is SessionCommandResult.Applied)
        try {
            ActivityScenario.launch(BackupActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    assertTrue("the shared Compose page is the activity's whole content",
                        requireNotNull(activity.findViewById<android.view.ViewGroup>(android.R.id.content))
                            .getChildAt(0) is androidx.compose.ui.platform.AbstractComposeView)
                    assertFalse(activity.isFinishing())
                }
                scenario.recreate()
                scenario.onActivity { activity ->
                    assertTrue("the shared Compose page is the activity's whole content",
                        requireNotNull(activity.findViewById<android.view.ViewGroup>(android.R.id.content))
                            .getChildAt(0) is androidx.compose.ui.platform.AbstractComposeView)
                    assertFalse(activity.isFinishing())
                }
            }
        } finally {
            DeviceTestSupport.wipePreferences(context)
        }
    }

    /**
     * #923 "Single-tap doesn't work anymore": both tap actions are preference-driven and default
     * to nothing (upstream's documented default). Every value the settings list offers must map
     * back to a [Constants.TapMode], otherwise the card tap handler can never run that action.
     */
    @Test
    fun tapPreferencesDefaultToNothingAndMapEveryListedValue() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = DeviceTestSupport.freshPreferences(context)
        try {
            val settings = Settings(context)
            assertEquals(Constants.TapMode.NOTHING, settings.getTapSingle())
            assertEquals(Constants.TapMode.NOTHING, settings.getTapDouble())

            val key = context.getString(R.string.settings_key_tap_single)
            for (mode in Constants.TapMode.values()) {
                preferences.edit().putString(key, mode.name.lowercase(java.util.Locale.ROOT)).commit()
                assertEquals("the settings value for $mode is not mapped back", mode,
                    settings.getTapSingle())
            }
        } finally {
            DeviceTestSupport.wipePreferences(context)
        }
    }

    @Test
    fun settingsScreenLaunchesWithFreshDefaultsAndUnlockedVault() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        DeviceTestSupport.freshPreferences(context)

        val generation = VaultSession.beginUnlock().generation
        val key = SecretKeySpec(ByteArray(32) { 0x5a }, "AES")
        assertTrue(VaultSession.activate(key, generation) is SessionCommandResult.Applied)
        try {
            ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    assertTrue("the shared Compose page is the activity's whole content",
                        requireNotNull(activity.findViewById<android.view.ViewGroup>(android.R.id.content))
                            .getChildAt(0) is androidx.compose.ui.platform.AbstractComposeView)
                    assertFalse(activity.isFinishing())
                    val dispatch = SettingsActivity::class.java.getDeclaredMethod("dispatchSettingsOverviewAction", String::class.java)
                        .apply { isAccessible = true }
                    dispatch.invoke(activity, "singleTap")
                    val field = SettingsActivity::class.java.getDeclaredField("settingsConfirmationPrompt")
                        .apply { isAccessible = true }
                    val choice = field.get(activity) as com.fairuniversal.offlineotp.ui.host.SingleChoiceSelectionComposeView
                    val store = com.fairuniversal.offlineotp.Utilities.AppPreferences.getDefaultSharedPreferences(activity)
                    choice.confirmSelection(0)
                    assertEquals(Constants.TapMode.NOTHING.name.lowercase(java.util.Locale.ROOT),
                        store.getString(activity.getString(R.string.settings_key_tap_single), "missing"))
                    assertFalse("changing the Settings option finished the screen", activity.isFinishing())
                }
                scenario.recreate()
                scenario.onActivity { activity ->
                    assertTrue("the shared Compose page is the activity's whole content",
                        requireNotNull(activity.findViewById<android.view.ViewGroup>(android.R.id.content))
                            .getChildAt(0) is androidx.compose.ui.platform.AbstractComposeView)
                    assertFalse(activity.isFinishing())
                }
            }
        } finally {
            DeviceTestSupport.wipePreferences(context)
        }
    }
}
