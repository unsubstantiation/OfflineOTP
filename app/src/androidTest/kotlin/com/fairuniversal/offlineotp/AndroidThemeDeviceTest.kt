/*
 * Copyright (c) 2026 unsubstantiation (fairuniversal.com)
 *
 * Exercise the shared settings hosts and native window contract. No fabricated framework
 * dialog is opened: application dialogs now use common Compose, not native widget styles.
 */
package com.fairuniversal.offlineotp

import android.content.Context
import android.widget.EditText
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import com.fairuniversal.offlineotp.Activities.IntroScreenActivity
import com.fairuniversal.offlineotp.Activities.SettingsActivity
import com.fairuniversal.offlineotp.Utilities.DatabaseHelper
import com.fairuniversal.offlineotp.Utilities.SessionCommandResult
import com.fairuniversal.offlineotp.Utilities.VaultSession
import javax.crypto.spec.SecretKeySpec

@RunWith(AndroidJUnit4::class)
class AndroidThemeDeviceTest {
    @Test
    fun sharedSettingsDialogsPreserveValuesAndProtectInputsForEveryThemeHook() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assumeTrue("refusing to clear preferences beside an existing vault", DatabaseHelper.canInitialize(context))
        DeviceTestSupport.finishActivities()
        val preferences = DeviceTestSupport.freshPreferences(context)
        val generation = VaultSession.beginUnlock().generation
        assertTrue(VaultSession.activate(SecretKeySpec(ByteArray(32) { 0x5a }, "AES"), generation)
            is SessionCommandResult.Applied)
        try {
            for (theme in listOf("light", "dark", "black")) {
                preferences.edit()
                    .putString(context.getString(R.string.settings_key_theme_mode), "manual")
                    .putString(context.getString(R.string.settings_key_theme), theme).commit()
                ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
                    scenario.onActivity { activity ->
                        assertFalse(activity.isFinishing())
                        val dispatch = SettingsActivity::class.java.getDeclaredMethod("dispatchSettingsOverviewAction", String::class.java)
                            .apply { isAccessible = true }
                        val field = SettingsActivity::class.java.getDeclaredField("settingsConfirmationPrompt")
                            .apply { isAccessible = true }
                        val before = requireNotNull(preferences.getAll()).mapValues { (_, value) -> if (value is Set<*>) value.toSet() else value }
                        for (route in listOf("singleTap", "searchIncludes", "revealTimeout", "authentication")) {
                            dispatch.invoke(activity, route)
                            val host = field.get(activity) as com.fairuniversal.offlineotp.ui.host.ComposeDialogHost
                            assertNotNull("$route did not attach a shared settings form", host.parent)
                            host.dismiss()
                            assertEquals("canceling $route wrote preferences", before, preferences.getAll())
                        }
                        // Both protected-input forms now live in shared Compose shells, not DialogPreference.
                        for (method in listOf("showSharedAuthenticationPassword", "showSharedSeparateBackupPassword")) {
                            SettingsActivity::class.java.getDeclaredMethod(method).apply { isAccessible = true }.invoke(activity)
                            val host = field.get(activity) as com.fairuniversal.offlineotp.ui.host.ConfirmedSecretPreferenceComposeView
                            val state = host.javaClass.getDeclaredField("state").apply { isAccessible = true }.get(host) as com.fairuniversal.offlineotp.ui.unlock.CredentialPairState
                            val protectionView = host.javaClass.getDeclaredField("protectedContent").apply { isAccessible = true }.get(host) as android.view.View
                            assertFalse(protectionView.isSaveEnabled)
                            assertFalse(state.revealed)
                            // Common Compose owns field colors/masking; native policy must surround
                            // the actual dialog child, not just the activity's host view.
                            if (com.fairuniversal.offlineotp.Utilities.Settings(activity).getBlockAccessibility())
                                assertEquals(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS, protectionView.getImportantForAccessibility())
                            if (com.fairuniversal.offlineotp.Utilities.Settings(activity).getBlockAutofill())
                                assertEquals(android.view.View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS, protectionView.getImportantForAutofill())
                            state.changePassword("temporary test password"); state.changeConfirmation("temporary test password")
                            host.dismiss()
                            host.confirm()
                            assertEquals("", state.password)
                            assertEquals("", state.confirmation)
                            assertEquals("dismissed credential form changed preferences", before, preferences.getAll())
                        }
                    }
                }
            }
        } finally {
            DeviceTestSupport.finishActivities()
            DeviceTestSupport.wipePreferences(context)
        }
    }

    @Test
    fun settingsWindowMountsOnlyTheSharedPageAcrossThemeHooks() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assumeTrue("refusing to clear preferences beside an existing vault", DatabaseHelper.canInitialize(context))
        DeviceTestSupport.finishActivities()
        val preferences = DeviceTestSupport.freshPreferences(context)
        val generation = VaultSession.beginUnlock().generation
        assertTrue(VaultSession.activate(SecretKeySpec(ByteArray(32) { 0x41 }, "AES"), generation)
            is SessionCommandResult.Applied)
        try {
            for (theme in listOf("light", "dark", "black")) {
                preferences.edit()
                    .putString(context.getString(R.string.settings_key_theme_mode), "manual")
                    .putString(context.getString(R.string.settings_key_theme), theme).commit()
                ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
                    scenario.onActivity { activity ->
                        val root = requireNotNull(activity.findViewById<android.view.ViewGroup>(android.R.id.content))
                        assertTrue(root.getChildAt(0) is com.fairuniversal.offlineotp.ui.host.VaultPageComposeView)
                        assertEquals(null, ThemeDeviceTestSupport.firstView(root, EditText::class.java))
                        assertEquals(null, ThemeDeviceTestSupport.firstView(root, TextView::class.java))
                        val background = activity.resources.getIdentifier("forest_background", "color", activity.getPackageName())
                        assertTrue(background != 0)
                        ThemeDeviceTestSupport.assertDrawableColor("$theme window",
                            requireNotNull(activity.getWindow().decorView.background),
                            ContextCompat.getColor(activity, background), activity)
                    }
                }
            }
        } finally {
            DeviceTestSupport.finishActivities()
            DeviceTestSupport.wipePreferences(context)
        }
    }

    @Test
    fun onboardingMountsTheSharedComposeWizard() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assumeTrue("refusing to clear preferences beside an existing vault", DatabaseHelper.canInitialize(context))
        DeviceTestSupport.finishActivities()
        DeviceTestSupport.freshPreferences(context)
        try {
            ActivityScenario.launch(IntroScreenActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val content = requireNotNull(activity.findViewById<android.view.ViewGroup>(android.R.id.content))
                    val wizard = content.getChildAt(0)
                    assertTrue("the wizard must mount the shared Compose host, not the library pager",
                        wizard is com.fairuniversal.offlineotp.ui.host.SetupWizardComposeView)
                    assertEquals(0, (wizard as com.fairuniversal.offlineotp.ui.host.SetupWizardComposeView).currentStep())
                }
            }
        } finally {
            DeviceTestSupport.finishActivities()
            DeviceTestSupport.wipePreferences(context)
        }
    }

}
