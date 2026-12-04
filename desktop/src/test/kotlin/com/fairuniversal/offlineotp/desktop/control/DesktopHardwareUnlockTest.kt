package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.ui.vault.ManualEntryInput
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import javax.crypto.SecretKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopHardwareUnlockTest {
    private class Queue : Executor {
        val tasks = arrayListOf<Runnable>()
        override fun execute(command: Runnable) { tasks.add(command) }
        fun run() = tasks.removeAt(0).run()
    }
    private class Key : SecretKey {
        var destroyed = false
        override fun getAlgorithm() = "AES"
        override fun getFormat() = "RAW"
        override fun getEncoded() = ByteArray(32)
        override fun destroy() { destroyed = true }
    }
    private fun loaded(key: SecretKey) = VaultController.Session.Loaded(arrayListOf(ManualEntryInput(secret = "JBSWY3DPEHPK3PXP").build()), key)
    @Test fun successTransfersKeyOnceAndWipesPinBeforeUiDelivery() {
        val worker = Queue(); val ui = Queue(); val key = Key(); val result = loaded(key); var adopted = false
        val owner = DesktopHardwareUnlock(worker, ui::execute, { pin, _ ->
            assertEquals("1234", String(pin!!)); HardwareKeyManager.Result.Ok(key)
        }, { assertTrue(it === key); result }, {}, { adopted = it === result })
        val pin = "1234".toCharArray()
        owner.submit(pin); assertFalse(owner.submit(charArrayOf('x')))
        worker.run(); assertTrue(pin.all { it == ' ' }); assertFalse(adopted); assertFalse(key.destroyed)
        ui.run(); assertTrue(adopted); owner.close(); assertFalse(key.destroyed)
        DesktopUnlockOperation.discard(result)
    }
    @Test fun queuedResultIsDestroyedImmediatelyOnClose() {
        val worker = Queue(); val ui = Queue(); val key = Key(); val result = loaded(key)
        val owner = DesktopHardwareUnlock(worker, ui::execute, { _, _ -> HardwareKeyManager.Result.Ok(key) }, { result }, {}, { error("late") })
        owner.submit(charArrayOf()); worker.run(); owner.close()
        assertTrue(key.destroyed); assertTrue(result.entries.isEmpty()); ui.run()
    }
    @Test fun cancellationDuringRecoveryNeverOpensVaultAndDestroysRecoveredKey() {
        val worker = Queue(); val ui = Queue(); val key = Key(); var opens = 0
        lateinit var owner: DesktopHardwareUnlock
        owner = DesktopHardwareUnlock(worker, ui::execute, { _, token ->
            owner.close(); assertTrue(token.isCanceled()); HardwareKeyManager.Result.Ok(key)
        }, { opens++; loaded(it) }, {}, { error("late") })
        val pin = charArrayOf('x'); owner.submit(pin); worker.run()
        assertTrue(key.destroyed); assertEquals(0, opens); assertTrue(pin.all { it == ' ' })
    }
    @Test fun failedOpenAndDifferentSessionKeyReleaseRecoveredKey() {
        for (success in listOf(false, true)) {
            val worker = Queue(); val ui = Queue(); val recovered = Key(); val adopted = Key()
            var result: VaultController.Session? = null
            val owner = DesktopHardwareUnlock(worker, ui::execute, { _, _ -> HardwareKeyManager.Result.Ok(recovered) }, {
                if (success) loaded(adopted) else error("private failure")
            }, {}, { result = it })
            owner.submit(charArrayOf()); worker.run(); assertTrue(recovered.destroyed); ui.run()
            assertTrue(if (success) result is VaultController.Session.Loaded else result is VaultController.Session.Error)
            owner.close(); result?.let(DesktopUnlockOperation::discard)
        }
    }
    @Test fun cancelAbandonsAWaitWithoutReportingOrAdoptingARecoveredKey() {
        val worker = Queue(); val ui = Queue(); val key = Key(); var opens = 0
        var delivered: VaultController.Session? = null
        var busyStates = arrayListOf<Boolean>()
        lateinit var owner: DesktopHardwareUnlock
        // The key answers the touch prompt after the user gave up: the recovered key must be
        // released instead of being opened, adopted or reported as a failure.
        owner = DesktopHardwareUnlock(worker, ui::execute, { _, _ -> HardwareKeyManager.Result.Ok(key) },
            { opens++; assertTrue(owner.cancel()); loaded(it) }, { busyStates.add(it) }, { delivered = it })
        assertFalse(owner.cancel())
        assertTrue(owner.submit(charArrayOf('1', '2', '3', '4')))
        worker.run(); ui.run()
        assertEquals(1, opens); assertNull(delivered)
        assertTrue(key.destroyed)
        // A second cancel cannot abandon an attempt that already finished.
        assertFalse(owner.cancel())
        // The host is not left waiting: the busy envelope closes even though nothing is reported.
        assertEquals(listOf(true, false), busyStates)
        owner.close()
    }
    @Test fun cancelBeforeTheWorkerRunsWipesTheUntakenPinAndReportsNothing() {
        val worker = Queue(); val ui = Queue(); var calls = 0
        var delivered: VaultController.Session? = null
        val owner = DesktopHardwareUnlock(worker, ui::execute, { _, _ -> calls++; HardwareKeyManager.Result.NoKey },
            { error("unexpected") }, {}, { delivered = it })
        val pin = charArrayOf('x')
        owner.submit(pin); assertTrue(owner.cancel())
        assertTrue(pin.all { it == ' ' })
        worker.run(); ui.run()
        assertEquals(0, calls); assertNull(delivered)
        owner.close()
    }
    @Test fun cancelIsRefusedOnceTheAttemptWasDelivered() {
        val worker = Queue(); val ui = Queue(); val key = Key(); val result = loaded(key)
        var delivered: VaultController.Session? = null
        val owner = DesktopHardwareUnlock(worker, ui::execute, { _, _ -> HardwareKeyManager.Result.Ok(key) },
            { result }, {}, { delivered = it })
        owner.submit(charArrayOf())
        worker.run(); ui.run()
        assertTrue(delivered === result)
        // A finished attempt cannot be abandoned, so a stale press cannot affect the next one.
        assertFalse(owner.cancel())
        owner.close(); DesktopUnlockOperation.discard(result)
    }
    @Test fun queuedCancellationAndRejectionWipePin() {
        val worker = Queue(); val ui = Queue(); var calls = 0
        val owner = DesktopHardwareUnlock(worker, ui::execute, { _, _ -> calls++; HardwareKeyManager.Result.NoKey }, { error("unexpected") }, {}, {})
        val pin = charArrayOf('x'); owner.submit(pin); owner.close(); worker.run()
        assertEquals(0, calls); assertTrue(pin.all { it == ' ' })
        val rejected = DesktopHardwareUnlock(Executor { throw RejectedExecutionException() }, ui::execute,
            { _, _ -> error("unexpected") }, { error("unexpected") }, {}, {})
        val second = charArrayOf('x'); rejected.submit(second); assertTrue(second.all { it == ' ' }); rejected.close()
    }
}
