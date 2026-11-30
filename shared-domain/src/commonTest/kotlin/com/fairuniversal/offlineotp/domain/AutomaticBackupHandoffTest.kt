package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class AutomaticBackupHandoffTest {
    @Test fun queuedInputCannotMutateOrPublishBeforeTransfer() {
        val work = AutomaticBackupHandoff()
        assertFalse(work.active())
        assertFalse(work.finish())
        assertTrue(work.take())
        assertTrue(work.active())
        assertFalse(work.take())
        assertTrue(work.active())
    }
    @Test fun cancelBeforeTransferNeverReleasesInputOrCompletionAuthority() {
        val work = AutomaticBackupHandoff()
        repeat(2) { work.cancel() }
        assertFalse(work.take())
        assertFalse(work.active())
        assertFalse(work.finish())
    }
    @Test fun cancelAfterTransferRevokesEverySubsequentEffectAndCompletion() {
        val work = AutomaticBackupHandoff()
        assertTrue(work.take())
        assertTrue(work.active())
        work.cancel()
        assertFalse(work.active())
        assertFalse(work.finish())
        assertFalse(work.take())
    }
    @Test fun completionIsOneUseAndClosesMutationAuthority() {
        val work = AutomaticBackupHandoff()
        work.take()
        assertTrue(work.finish())
        assertFalse(work.active())
        assertFalse(work.finish())
        assertFalse(work.take())
        work.cancel()
        assertFalse(work.finish())
    }
    @Test fun foreignCancellationDoesNotRevokeNewWork() {
        val old = AutomaticBackupHandoff()
        old.take()
        val fresh = AutomaticBackupHandoff()
        fresh.take()
        old.cancel()
        assertTrue(fresh.active())
        assertTrue(fresh.finish())
        assertFalse(old.finish())
        assertEquals("AutomaticBackupHandoff(redacted)", fresh.toString())
    }
}
