/*
 * Copyright (c) 2026 unsubstantiation (fairuniversal.com)
 *
 * Exercise shared Settings credential adapters and the AppCompat dialogs that remain. In
 * particular, inspect the window drawable itself: AppCompat's stock drawable is white when a
 * framework AlertDialog loads it without AppCompat's tint manager.
 *
 * The AppCompat password prompt this test used to theme is deleted: an encrypted backup password
 * now arrives through the shared Compose prompts (`EncryptedExportComposeView` /
 * `EncryptedRestorePasswordComposeView`), which are Compose hosts and are themed by ForestTheme
 * rather than by an AppCompat window drawable. The protected-input forms below are the Compose
 * hosts this test can still inspect.
 */
package com.fairuniversal.offlineotp

import android.app.AlertDialog
import android.content.Context
import android.widget.EditText
import android.widget.ListView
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
                        for (route in listOf("singleTap", "search", "revealTimeout", "authentication")) {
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
                            val native = host.javaClass.getDeclaredMethod("getNativeInput").apply { isAccessible = true }.invoke(host) as android.view.View
                            val input = requireNotNull(native.findViewById<EditText>(R.id.passwordEdit))
                            val confirmation = requireNotNull(native.findViewById<EditText>(R.id.passwordConfirm))
                            val surface = ThemeDeviceTestSupport.surface(activity)
                            ThemeDeviceTestSupport.assertTextReadable("$theme credential input", input, surface)
                            ThemeDeviceTestSupport.assertTextReadable("$theme credential hint", input, surface, hint = true)
                            assertFalse(input.isSaveEnabled)
                            assertFalse(confirmation.isSaveEnabled)
                            assertTrue(input.transformationMethod is android.text.method.PasswordTransformationMethod)
                            assertTrue(confirmation.transformationMethod is android.text.method.PasswordTransformationMethod)
                            input.setText("temporary test password"); confirmation.setText("temporary test password")
                            host.dismiss()
                            host.confirm() // A detached callback must not submit credentials.
                            assertEquals("", input.text.toString())
                            assertEquals("", confirmation.text.toString())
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
    fun ordinaryFrameworkAlertAndAppCompatPasswordPromptUseTheSameSurface() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assumeTrue("refusing to clear preferences beside an existing vault", DatabaseHelper.canInitialize(context))
        DeviceTestSupport.finishActivities()
        DeviceTestSupport.freshPreferences(context)
        val generation = VaultSession.beginUnlock().generation
        assertTrue(VaultSession.activate(SecretKeySpec(ByteArray(32) { 0x41 }, "AES"), generation)
            is SessionCommandResult.Applied)
        try {
            ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val surface = ThemeDeviceTestSupport.surface(activity)
                    val alert = AlertDialog.Builder(activity)
                        .setTitle(R.string.settings_dialog_title_error)
                        .setMessage(R.string.settings_dialog_msg_encryption_invalid_with_auth)
                        .setPositiveButton(android.R.string.ok, null)
                        .create()
                    alert.show()
                    try {
                        assertDialog("ordinary alert", alert, activity, standardButtons = false)
                        val message = requireNotNull(alert.findViewById<android.widget.TextView>(android.R.id.message))
                        ThemeDeviceTestSupport.assertTextReadable("alert message", message, surface)
                        ThemeDeviceTestSupport.assertTextReadable("alert button",
                            requireNotNull(alert.getButton(AlertDialog.BUTTON_POSITIVE)), surface)
                    } finally { alert.dismiss() }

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

    private fun assertDialog(label: String, dialog: AlertDialog, context: Context, standardButtons: Boolean = true) {
        ThemeDeviceTestSupport.assertDialogSurface(label, dialog.window, context)
        if (standardButtons) {
            val cancel = requireNotNull(dialog.getButton(AlertDialog.BUTTON_NEGATIVE))
            ThemeDeviceTestSupport.assertTextReadable("$label cancel", cancel, ThemeDeviceTestSupport.surface(context))
        }
    }

    private fun assertListReadable(label: String, list: ListView, surface: Int) {
        val adapter = requireNotNull(list.adapter)
        assertTrue("$label is empty", adapter.getCount() > 0)
        val row = adapter.getView(0, null, list)
        val text = requireNotNull(ThemeDeviceTestSupport.firstText(row))
        ThemeDeviceTestSupport.assertTextReadable("$label row", text, surface)
    }
}
