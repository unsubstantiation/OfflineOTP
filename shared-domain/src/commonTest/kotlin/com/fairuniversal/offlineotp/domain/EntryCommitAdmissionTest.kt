package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class EntryCommitAdmissionTest {
    @Test fun successfulCompletionIsExactlyOnce() {
        val ticket = assertNotNull(EntryCommitAdmission.begin(2, 3, true))
        assertTrue(ticket.complete(2, 3, true))
        assertFalse(ticket.complete(2, 3, true))
        assertEquals("EntryCommitAdmission(redacted)", ticket.toString())
    }
    @Test fun staleSessionRevisionOrRevocationConsumesWithoutPublication() {
        for ((generation, revision, permitted) in listOf(Triple(3L, 3L, true), Triple(2L, 4L, true), Triple(2L, 3L, false))) {
            val ticket = assertNotNull(EntryCommitAdmission.begin(2, 3, true))
            assertFalse(ticket.complete(generation, revision, permitted))
            assertFalse(ticket.complete(2, 3, true))
        }
    }
    @Test fun cancelIsTerminalAndIdempotent() {
        val ticket = assertNotNull(EntryCommitAdmission.begin(0, 0, true))
        ticket.cancel(); ticket.cancel()
        assertFalse(ticket.complete(0, 0, true))
    }
    @Test fun invalidOrExhaustedRevisionNeverAuthorizesAWrite() {
        assertNull(EntryCommitAdmission.begin(0, 0, false))
        assertNull(EntryCommitAdmission.begin(-1, 0, true))
        assertNull(EntryCommitAdmission.begin(0, -1, true))
        assertNull(EntryCommitAdmission.begin(0, Long.MAX_VALUE, true))
        assertNotNull(EntryCommitAdmission.begin(Long.MAX_VALUE, Long.MAX_VALUE - 1, true))
    }
    private class Port : EntryCommitPort {
        var generation = 2L
        var revision = 3L
        var permitted = true
        var writes = 0
        var staleAfterWrite = false
        var failState = false
        var failWrite = false
        var result = EntryPersistenceDecision.SAVED
        override fun state(): EntryCommitState {
            if (failState) error("private state")
            return EntryCommitState(generation, revision, permitted)
        }
        override fun persist(): EntryPersistenceDecision {
            writes++
            if (failWrite) error("private path")
            if (staleAfterWrite) generation++
            return result
        }
    }
    @Test fun executorOwnsPreflightPersistAndConsumingCompletion() {
        val ticket = assertNotNull(EntryCommitAdmission.begin(2, 3, true))
        val port = Port()
        assertEquals(EntryPersistenceDecision.SAVED, EntryCommitExecutor().execute(ticket, port))
        assertEquals(1, port.writes)
        assertEquals(EntryPersistenceDecision.STALE, EntryCommitExecutor().execute(ticket, port))
        assertEquals(1, port.writes)
    }
    @Test fun staleBeforeWriteNeverPersistsAndStaleAfterWriteNeverPublishes() {
        for (after in listOf(false, true)) {
            val ticket = assertNotNull(EntryCommitAdmission.begin(2, 3, true))
            val port = Port().apply { if (after) staleAfterWrite = true else revision++ }
            assertEquals(EntryPersistenceDecision.STALE, EntryCommitExecutor().execute(ticket, port))
            assertEquals(if (after) 1 else 0, port.writes)
            assertFalse(ticket.current(2, 3, true))
        }
    }
    @Test fun failureAndRecoveryRemainDistinctAndAlwaysConsumeTicket() {
        for (decision in listOf(EntryPersistenceDecision.FAILED, EntryPersistenceDecision.RECOVERY_REQUIRED)) {
            val ticket = assertNotNull(EntryCommitAdmission.begin(2, 3, true))
            val port = Port().apply { result = decision }
            assertEquals(decision, EntryCommitExecutor().execute(ticket, port))
            assertFalse(ticket.complete(2, 3, true))
        }
        for (duringState in listOf(false, true)) {
            val ticket = assertNotNull(EntryCommitAdmission.begin(2, 3, true))
            val port = Port().apply { if (duringState) failState = true else failWrite = true }
            assertEquals(EntryPersistenceDecision.FAILED, EntryCommitExecutor().execute(ticket, port))
            assertFalse(ticket.complete(2, 3, true))
        }
    }

}
