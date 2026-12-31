/*
 * Copyright (c) 2026 unsubstantiation (fairuniversal.com)
 *
 * Pins the SessionController listener contract that a lock/unlock re-entrancy crash depends on.
 */
package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.SessionFailure
import com.fairuniversal.offlineotp.domain.SessionLockReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.spec.SecretKeySpec

class SessionControllerLockNotificationTest {

    /**
     * Lock listeners must fire only on a transition to Locked; change listeners fire on every
     * transition. Firing lock listeners on beginUnlock/activate/fail is wrong (the vault is not
     * locked) and, through the UI lock listener, re-enters the lock handler: authenticate() calls
     * beginUnlock(), whose notification runs onVaultLocked() synchronously, which resets the
     * pending-auth guard and calls authenticate() again, recursing until the stack overflows.
     */
    @Test fun lockListenersFireOnlyOnLockAndChangeListenersOnEveryTransition() {
        val session = SessionController(Any())
        var lockEvents = 0
        var changeEvents = 0
        session.addLockListener(Runnable { lockEvents++ })
        session.addChangeListener(Runnable { changeEvents++ })
        val key = SecretKeySpec(ByteArray(32) { 1 }, "AES")

        // beginUnlock: Unlocking — lock listeners stay silent, change listeners fire.
        val attempt = session.beginUnlock()
        assertEquals(0, lockEvents)
        assertEquals(1, changeEvents)

        // activate: Unlocked — lock listeners stay silent, change listeners fire.
        assertTrue(session.activate(key, attempt.generation) is SessionCommandResult.Applied)
        assertEquals(0, lockEvents)
        assertEquals(2, changeEvents)

        // lock: Locked — both fire.
        session.lock(SessionLockReason.AUTHENTICATION)
        assertEquals(1, lockEvents)
        assertEquals(3, changeEvents)

        // fail: Failed — lock listeners stay silent, change listeners fire.
        session.fail(SessionFailure.VAULT_UNAVAILABLE)
        assertEquals(1, lockEvents)
        assertEquals(4, changeEvents)

        // A fresh lock after a failed session fires lock listeners again.
        session.beginUnlock()
        assertEquals(1, lockEvents)
        assertEquals(5, changeEvents)
        session.lock(SessionLockReason.EXPLICIT)
        assertEquals(2, lockEvents)
        assertEquals(6, changeEvents)
    }

    /**
     * The exact re-entrancy shape from the crash: a lock is handled, then authenticate() calls
     * beginUnlock() while the lock handler is still on the stack. The beginUnlock notification must
     * not re-fire the lock listener, or onVaultLocked() would re-enter and loop to a StackOverflow.
     */
    @Test fun beginUnlockDuringLockHandlingDoesNotRefireTheLockListener() {
        val session = SessionController(Any())
        var lockEvents = 0
        session.addLockListener(Runnable { lockEvents++ })
        val key = SecretKeySpec(ByteArray(32) { 1 }, "AES")

        session.beginUnlock()
        assertTrue(session.activate(key, session.snapshot().generation) is SessionCommandResult.Applied)
        session.lock(SessionLockReason.AUTHENTICATION)
        assertEquals(1, lockEvents)

        // authenticate() calls beginUnlock() from inside the lock handler; this must be silent.
        session.beginUnlock()
        assertEquals(1, lockEvents)
    }
}
