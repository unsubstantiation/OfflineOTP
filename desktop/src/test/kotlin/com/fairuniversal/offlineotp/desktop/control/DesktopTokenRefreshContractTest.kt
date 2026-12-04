/*
 * Copyright (c) 2026 unsubstantiation (fairuniversal.com)
 *
 * Headless vectors for the shared timer and desktop token refresh using a manually driven scheduler, so no Swing timer or
 * display is needed to verify tick re-arming, stopping and OTP refresh.
 */
package com.fairuniversal.offlineotp.desktop.control

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.ScreenTimerController
import com.fairuniversal.offlineotp.Utilities.TokenCalculator
import javax.crypto.KeyGenerator
import java.util.ArrayList

class DesktopTokenRefreshContractTest {

    private class FakeScheduler : ScreenTimerController.Scheduler {
        private val posted = HashMap<Runnable, Long>()
        var now = 10_000L

        override fun postDelayed(runnable: Runnable, delayMillis: Long) {
            posted[runnable] = delayMillis
        }

        override fun remove(runnable: Runnable) {
            posted.remove(runnable)
        }

        override fun elapsedRealtime(): Long = now

        fun hasTickScheduled(): Boolean = posted.isNotEmpty()

        fun runOneTick(): Runnable? {
            val runnable = posted.keys.firstOrNull() ?: return null
            // The controller removes/repairs its own references; capture before running.
            runnable.run()
            return runnable
        }
    }

    private fun entry(): Entry =
        Entry(Entry.OTPType.TOTP, "JBSWY3DPEHPK3PXP", 30, 6, "Issuer", "label",
            TokenCalculator.HashAlgorithm.SHA1, ArrayList())

    @Test
    fun startReArmsTheTickAndEachTickRefreshesTokens() {
        val scheduler = FakeScheduler()
        val state = DesktopVaultState(KeyGenerator.getInstance("AES").generateKey())
        state.add(entry())
        var callbacks = 0
        ScreenTimerController(scheduler, Runnable { state.refreshTokens(); callbacks++ }, Runnable {}).use { timer ->
            timer.startTicks()
            assertTrue(scheduler.hasTickScheduled())

            scheduler.runOneTick()
            assertEquals(1, callbacks)
            assertNotNull(state.entries()[0].getCurrentOTP())

            // The shared controller re-arms its one-second loop after every run.
            scheduler.runOneTick()
            assertEquals(2, callbacks)

            timer.stopTicks()
            assertTrue(!scheduler.hasTickScheduled())
        }
    }

    @Test
    fun inactivityDeadlineInvokesAutoLockCallback() {
        val scheduler = FakeScheduler()
        val state = DesktopVaultState(KeyGenerator.getInstance("AES").generateKey())
        state.add(entry())
        var locked = 0
        ScreenTimerController(scheduler, Runnable {}, Runnable { locked++ }).use { timer ->
            timer.restartInactivity(5_000L)
            assertTrue(scheduler.hasTickScheduled())
            scheduler.now += 2_000L
            scheduler.runOneTick()
            assertEquals(0, locked)

            scheduler.now += 4_000L
            scheduler.runOneTick()
            assertEquals(1, locked)
        }
    }
}
