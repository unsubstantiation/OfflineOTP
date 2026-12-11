/*
 * Copyright (c) 2026 unsubstantiation (fairuniversal.com)
 *
 * State-level Android accessibility regression coverage for andOTP #498. The add menu, its TalkBack
 * scope juggling and the toolbar it lived in were deleted with the native main shell; the vault
 * screen is now a single shared Compose host inside one frame. TalkBack traversal itself still
 * requires a manual accessibility-service check.
 */
package com.fairuniversal.offlineotp

import android.content.Context
import android.view.View
import android.view.ViewGroup
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import com.fairuniversal.offlineotp.Activities.MainActivity
import com.fairuniversal.offlineotp.Utilities.DatabaseHelper
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.ui.vault.VaultComposeView

@RunWith(AndroidJUnit4::class)
class MainActivityAccessibilityDeviceTest {
    @Test
    fun sharedVaultFrameExposesOneAccessibleScreen() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        VaultSession.lock()
        assumeTrue("refusing to overwrite an existing vault", DatabaseHelper.canInitialize(context))

        // Fresh defaults plus "the backup warning was shown": MainActivity otherwise starts the
        // first-run wizard, which keeps it out of RESUMED.
        DeviceTestSupport.freshPreferences(context)
        try {
            DeviceTestSupport.createEmptyPasswordVault(context, 0x21)

            DeviceTestSupport.startActivity(context, MainActivity::class.java)
            // Not ActivityScenario.launch: MainActivity leaves RESUMED when the first-run wizard
            // or the authentication prompt is up, so the actual reason must be assertable here.
            val resumed = DeviceTestSupport.awaitResumed<MainActivity>()
            assertNotNull("MainActivity never resumed; on screen: " +
                DeviceTestSupport.resumedActivityNames(), resumed)
            val activity = requireNotNull(resumed)

            onMain {
                // One host, one screen: the frame holds the shared Compose view and nothing else.
                val container = requireNotNull(activity.findViewById<ViewGroup>(R.id.cardList))
                assertEquals("the vault frame holds more than the shared screen", 1, container.childCount)
                val host = container.getChildAt(0)
                assertTrue("the vault frame is not hosting the shared screen", host is VaultComposeView)
                assertTrue("the shared screen is not accessible",
                    host.getImportantForAccessibility() != View.IMPORTANT_FOR_ACCESSIBILITY_NO)
                // The native shell that used to sit beside it is gone, not merely hidden: the
                // frame is the content view's only child.
                val content = requireNotNull(activity.findViewById<ViewGroup>(android.R.id.content))
                assertEquals("the content view still holds a second screen", 1, content.childCount)
                assertSame("the vault frame is not the whole screen", container, content.getChildAt(0))
                assertEquals("the shared screen must fill the frame", ViewGroup.LayoutParams.MATCH_PARENT,
                    requireNotNull(host.layoutParams).height)
            }
            idle()
        } finally {
            DeviceTestSupport.finishActivities()
            DatabaseHelper.wipeDatabase(context)
            DeviceTestSupport.wipePreferences(context)
        }
    }

    private fun onMain(action: () -> Unit) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(action)
    }

    private fun idle() {
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    }
}
