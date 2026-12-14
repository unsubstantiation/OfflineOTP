package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.ui.portable.*
import com.fairuniversal.offlineotp.Utilities.ScreenTimerController
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopSettingsSaveLifetimeTest {
    private class Clock : ScreenTimerController.Scheduler {
        var now = 0L
        override fun postDelayed(runnable: Runnable, delayMillis: Long) {}
        override fun remove(runnable: Runnable) {}
        override fun elapsedRealtime() = now
    }
    private fun selection() = PortableCardDisplaySelection(PortableCardLayout.DEFAULT, false, true, null,
        true, PortableLabelDisplay.TRUNCATE, true, 0, true, PortableTapMode.REVEAL, PortableTapMode.NOTHING)
    private fun state() = DesktopVaultState(SecretKeySpec(ByteArray(32), "AES"))

    @Test fun failedAndThrowingTimeoutWritesLockImmediatelyWhenOldDeadlineExpires() {
        for (throwing in listOf(false, true)) {
            val state = state(); val clock = Clock()
            val settings = DesktopAutoLockSettings(state, { 30 }, { seconds, _ ->
                clock.now = 30_000
                if (throwing) error("write failure") else false
            })
            val lifetime = DesktopSessionLifetime(clock, 30) { settings.close(); state.lock() }
            try {
                settings.open(); val request = settings.pending!!
                assertFalse(settings.submit(request, 0, lifetime))
                assertTrue(state.isLocked); assertTrue(settings.pending == null)
                assertFalse(request.failed) // No stale failure rendering after lock.
                assertFalse(lifetime.checkActive())
            } finally { settings.close(); lifetime.close(); state.lock() }
        }
    }

    @Test fun failedAndThrowingLayoutWritesAlsoEnforceOldDeadline() {
        for (throwing in listOf(false, true)) {
            val state = state(); val clock = Clock(); var applies = 0
            val settings = DesktopLayoutSettings(state, { selection() }, {
                clock.now = 30_000
                if (throwing) error("write failure") else false
            })
            val lifetime = DesktopSessionLifetime(clock, 30) { settings.close(); state.lock() }
            try {
                settings.open(); val request = settings.pending!!
                assertFalse(settings.submit(request, selection().copy(layout = PortableCardLayout.FULL), lifetime::checkActive) { applies++ })
                assertTrue(state.isLocked); assertTrue(settings.pending == null)
                assertFalse(request.failed); assertEquals(0, applies)
            } finally { settings.close(); lifetime.close(); state.lock() }
        }
    }

    @Test fun successfulLayoutWriteCannotPublishAfterExpiryOrOwnerClosure() {
        for (expire in listOf(false, true)) {
            val state = state(); val clock = Clock(); var writes = 0; var applies = 0
            lateinit var settings: DesktopLayoutSettings
            settings = DesktopLayoutSettings(state, { selection() }, {
                writes++
                if (expire) clock.now = 30_000 else settings.close()
                true
            })
            val lifetime = DesktopSessionLifetime(clock, 30) { settings.close(); state.lock() }
            try {
                settings.open(); val request = settings.pending!!
                assertFalse(settings.submit(request, selection().copy(layout = PortableCardLayout.FULL), lifetime::checkActive) { applies++ })
                assertEquals(1, writes); assertEquals(0, applies)
                assertTrue(settings.pending == null); assertFalse(request.failed)
                if (expire) { assertTrue(state.isLocked); assertFalse(lifetime.checkActive()) }
            } finally { settings.close(); lifetime.close(); state.lock() }
        }
    }

    @Test fun replacedTimeoutRequestCannotDisableTimerOrClearNewDialog() {
        for (saved in listOf(false, true)) {
            val state = state(); val clock = Clock()
            lateinit var settings: DesktopAutoLockSettings
            var replacement: DesktopAutoLockSettings.Request? = null
            settings = DesktopAutoLockSettings(state, { 30 }, { seconds, _ ->
                settings.open(); replacement = settings.pending; saved
            })
            val lifetime = DesktopSessionLifetime(clock, 30) { state.lock() }
            try {
                settings.open(); val old = settings.pending!!
                clock.now = 20_000
                assertFalse(settings.submit(old, 0, lifetime))
                assertTrue(settings.pending === replacement); assertFalse(old.failed)
                clock.now = 30_000
                assertFalse(lifetime.checkActive()) // Not extended/reset/disabled by stale completion.
            } finally { settings.close(); lifetime.close(); state.lock() }
        }
    }

    @Test fun replacedLayoutRequestCannotApplyOrClearNewDialog() {
        for (saved in listOf(false, true)) {
            val state = state(); var applies = 0
            lateinit var settings: DesktopLayoutSettings
            var replacement: DesktopLayoutSettings.Request? = null
            settings = DesktopLayoutSettings(state, { selection() }, {
                settings.open(); replacement = settings.pending; saved
            })
            try {
                settings.open(); val old = settings.pending!!
                assertFalse(settings.submit(old, selection().copy(layout = PortableCardLayout.FULL), { true }) { applies++ })
                assertTrue(settings.pending === replacement); assertFalse(old.failed); assertEquals(0, applies)
            } finally { settings.close(); state.lock() }
        }
    }

    @Test fun reentrantLayoutGuardCannotAuthorizeDismissedRequestBeforeOrAfterWrite() {
        for (duringWrite in listOf(false, true)) {
            val state = state(); var writes = 0; var applies = 0
            lateinit var settings: DesktopLayoutSettings
            lateinit var request: DesktopLayoutSettings.Request
            settings = DesktopLayoutSettings(state, { selection() }, {
                writes++
                if (duringWrite) settings.dismiss(request)
                true
            })
            try {
                settings.open(); request = settings.pending!!
                assertFalse(settings.submit(request, selection().copy(layout = PortableCardLayout.FULL), {
                    if (!duringWrite) settings.dismiss(request)
                    true
                }) { applies++ })
                assertEquals(if (duringWrite) 1 else 0, writes); assertEquals(0, applies)
                assertTrue(settings.pending == null); assertFalse(request.failed)
            } finally { settings.close(); state.lock() }
        }
    }

    @Test fun successfulTimeoutWriteThatClosesOwnerDoesNotChangeLiveDeadline() {
        val state = state(); val clock = Clock()
        lateinit var settings: DesktopAutoLockSettings
        settings = DesktopAutoLockSettings(state, { 30 }, { seconds, _ -> settings.close(); true })
        val lifetime = DesktopSessionLifetime(clock, 30) { state.lock() }
        try {
            settings.open(); val request = settings.pending!!
            assertFalse(settings.submit(request, 0, lifetime))
            clock.now = 30_000
            assertFalse(lifetime.checkActive()); assertTrue(state.isLocked)
        } finally { settings.close(); lifetime.close(); state.lock() }
    }
    @Test fun atomicTimeoutCommitCannotReviveDeadlineThatExpiredDuringDiskWrite() {
        val state = state(); val clock = Clock(); var batches = 0
        val settings = DesktopAutoLockSettings(state, { 30 },
            writeSelection = { _, _ -> batches++; clock.now = 30_000; true })
        val lifetime = DesktopSessionLifetime(clock, 30) { settings.close(); state.lock() }
        try {
            settings.open(); val request = settings.pending!!
            assertFalse(settings.submit(request, 0, true, lifetime))
            assertEquals(1, batches); assertTrue(state.isLocked); assertFalse(request.failed)
            assertFalse(lifetime.checkActive())
        } finally { settings.close(); lifetime.close(); state.lock() }
    }

    @Test fun atomicTimeoutFailureKeepsDialogForRetryAndDoesNotUseIndividualWriters() {
        val state = state(); val clock = Clock(); var batches = 0; var fail = true
        val settings = DesktopAutoLockSettings(state, { 30 },
            writeSelection = { _, _ -> batches++; !fail })
        val lifetime = DesktopSessionLifetime(clock, 30) { state.lock() }
        try {
            settings.open(); val request = settings.pending!!
            assertFalse(settings.submit(request, 60, true, lifetime)); assertTrue(request.failed)
            assertTrue(lifetime.checkActive()); assertEquals(1, batches)
            fail = false
            assertTrue(settings.submit(request, 60, true, lifetime)); assertEquals(2, batches)
            assertTrue(settings.pending == null)
        } finally { settings.close(); lifetime.close(); state.lock() }
    }

}
