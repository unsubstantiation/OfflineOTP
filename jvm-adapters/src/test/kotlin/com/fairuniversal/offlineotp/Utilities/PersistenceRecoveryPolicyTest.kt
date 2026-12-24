package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.JournalAction
import com.fairuniversal.offlineotp.domain.PersistenceRecoveryPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class PersistenceRecoveryPolicyTest {
    @Test fun journalRecoveryTruthTableNeverDiscardsCommittedOrMalformedWork() {
        for (present in listOf(false, true)) for (valid in listOf(false, true))
        for (marker in listOf(false, true)) for (live in listOf(false, true))
        for (expected in listOf(false, true)) for (blocked in listOf(false, true)) {
            val action = PersistenceRecoveryPolicy.journal(present, valid, marker, live, expected, blocked)
            val wanted = when {
                blocked -> JournalAction.BLOCK
                !present -> if (live) JournalAction.BLOCK else JournalAction.NONE
                !valid || (live && (!expected || !marker)) -> JournalAction.BLOCK
                marker -> JournalAction.PROMOTE
                else -> JournalAction.DISCARD
            }
            assertEquals(wanted, action)
        }
    }
    @Test fun initializationCannotOverwriteAnyRecoveryArtifact() {
        for (vault in listOf(false, true)) for (backup in listOf(false, true)) for (pending in listOf(false, true))
            assertEquals(!vault && !backup && !pending, PersistenceRecoveryPolicy.canInitialize(vault, backup, pending))
    }
}
