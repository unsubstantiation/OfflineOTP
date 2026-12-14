package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.ui.portable.HardwareEnrollmentStage
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopHardwareEnrollmentTest {
    private fun state() = DesktopVaultState(SecretKeySpec(ByteArray(32) { 9 }, "AES"))
    @Test fun locksBeforeSchedulingUsesDetachedKeyAndDestroysItBeforeDelivery() {
        val state = state(); val source = state.key; val worker = ManualExecutor(); val ui = ManualExecutor(); var key: SecretKey? = null
        lateinit var owner: DesktopHardwareEnrollment
        owner = DesktopHardwareEnrollment(state, worker, ui::execute, {
            assertTrue(owner.busy); state.lock()
        }, { pin, copied, _ ->
            assertTrue(state.isLocked); assertTrue(copied !== source); key = copied
            assertTrue(copied.encoded.all { it == 9.toByte() }); assertEquals("1234", String(pin!!))
            HardwareKeyManager.Result.Ok(Unit)
        }, {})
        val pin = "1234".toCharArray()
        assertTrue(owner.submit(pin) { true }); assertTrue(state.isLocked); assertTrue(owner.busy)
        assertFalse(owner.submit(charArrayOf()) { true }); worker.run()
        assertTrue(key!!.isDestroyed); assertTrue(pin.all { it == ' ' }); assertTrue(owner.busy)
        ui.run(); assertEquals(HardwareEnrollmentStage.ENROLLED, owner.status); owner.close()
    }
    @Test fun authorityReentryCannotSnapshotOrScheduleASecondEnrollment() {
        val state = state(); val worker = ManualExecutor(); val ui = ManualExecutor(); var calls = 0
        val owner = DesktopHardwareEnrollment(state, worker, ui::execute, state::lock,
            { _, _, _ -> calls++; HardwareKeyManager.Result.Ok(Unit) }, {})
        try {
            val nested = charArrayOf('n')
            assertTrue(owner.submit(charArrayOf('p')) {
                assertFalse(owner.submit(nested) { true })
                true
            })
            assertTrue(nested.all { it == ' ' })
            assertEquals(1, worker.tasks.size)
            worker.run(); ui.run()
            assertEquals(1, calls)
            assertEquals(HardwareEnrollmentStage.ENROLLED, owner.status)
        } finally { owner.close(); state.lock() }
    }

    @Test fun noLockOrExpiredAuthorityNeverCallsProvider() {
        val state = state(); val worker = ManualExecutor(); val ui = ManualExecutor()
        val owner = DesktopHardwareEnrollment(state, worker, ui::execute, {}, { _, _, _ -> error("unexpected") }, {})
        try {
            val pin = charArrayOf('x'); assertFalse(owner.submit(pin) { false }); assertTrue(pin.all { it == ' ' })
            assertFalse(owner.submit(charArrayOf('x')) { true }); assertTrue(worker.tasks.isEmpty())
            assertEquals(HardwareEnrollmentStage.FAILED, owner.status)
        } finally { owner.close(); state.lock() }
    }
    @Test fun queuedAndInFlightCancellationCleanKeyAndSuppressLateResult() {
        for (inFlight in listOf(false, true)) {
            val state = state(); val worker = ManualExecutor(); val ui = ManualExecutor(); var calls = 0; var key: SecretKey? = null
            lateinit var owner: DesktopHardwareEnrollment
            owner = DesktopHardwareEnrollment(state, worker, ui::execute, state::lock, { _, k, token ->
                key = k; calls++; owner.close(); assertTrue(token.isCanceled()); HardwareKeyManager.Result.Ok(Unit)
            }, {})
            val pin = charArrayOf('x'); owner.submit(pin) { true }
            if (!inFlight) owner.close()
            worker.run(); assertEquals(if (inFlight) 1 else 0, calls)
            assertTrue(pin.all { it == ' ' }); key?.let { assertTrue(it.isDestroyed) }
            if (inFlight) ui.run()
            assertEquals(HardwareEnrollmentStage.WORKING, owner.status)
        }
    }
    @Test fun failureAndExecutorRejectionLeaveLockedSessionAndCleanInputs() {
        for (reject in listOf(false, true)) {
            val state = state(); val worker = ManualExecutor(); val ui = ManualExecutor(); var key: SecretKey? = null
            val owner = DesktopHardwareEnrollment(state, if (reject) Executor { throw RejectedExecutionException() } else worker,
                ui::execute, state::lock, { _, k, _ -> key = k; error("private failure") }, {})
            val pin = charArrayOf('x'); owner.submit(pin) { true }
            if (!reject) { worker.run(); ui.run() }
            assertTrue(state.isLocked); assertTrue(pin.all { it == ' ' }); key?.let { assertTrue(it.isDestroyed) }
            assertEquals(HardwareEnrollmentStage.FAILED, owner.status); owner.close()
        }
    }
}
