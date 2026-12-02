package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class JournalRecoveryExecutorTest {
    private val id = "12345678-1234-1234-1234-123456789abc"
    private inner class Port : JournalTransactionPort {
        var pendingOnStage = false
        var decision = PersistenceCommit.COMMITTED
        var callback: (() -> Unit)? = null
        override fun writeJournal(bytes: ByteArray) { call("stage"); this.bytes = bytes.copyOf(); present = true; if (pendingOnStage) pendingWrite = true }
        override fun commitMetadata(transactionId: String): PersistenceCommit {
            call("commit"); callback?.invoke()
            if (decision == PersistenceCommit.COMMITTED) marker = transactionId
            return decision
        }
        var pendingWrite = false
        override fun journalHasPendingWrite() = pendingWrite
        var present = true
        var marker = id
        var bytes = id.encodeToByteArray() + ByteArray(28) { 7 }
        var vault = byteArrayOf(1)
        var journalMismatch = false
        var mismatch = false
        var stuckDelete = false
        var fail = ""
        val calls = mutableListOf<String>()
        val returned = mutableListOf<ByteArray>()
        private fun call(name: String) { calls += name; if (fail == name) error("IO") }
        override fun journalExists(): Boolean { call("exists"); return present }
        override fun readJournal(): ByteArray { call("journal"); return (if (journalMismatch) byteArrayOf(0) else bytes.copyOf()).also { returned += it } }
        override fun committedId(): String { call("marker"); return marker }
        override fun writeVault(ciphertext: ByteArray) { call("write"); vault = ciphertext.copyOf() }
        override fun readVault(): ByteArray { call("read"); return (if (mismatch) byteArrayOf(0) else vault.copyOf()).also { returned += it } }
        override fun deleteJournal() { call("delete"); if (!stuckDelete) present = false }
    }
    @Test fun committedPromotionVerifiedBeforeCleanup() {
        val p = Port()
        assertTrue(JournalRecoveryExecutor.recover(p, id, false))
        assertEquals(listOf("exists", "journal", "marker", "write", "read", "delete", "exists"), p.calls)
        assertContentEquals(ByteArray(28) { 7 }, p.vault)
        assertTrue(p.returned.all { b -> b.all { it == 0.toByte() } })
    }
    @Test fun uncommittedStartupDiscardsButLiveMismatchBlocks() {
        val p = Port().also { it.marker = "other" }
        assertTrue(JournalRecoveryExecutor.recover(p, null, false))
        assertFalse("write" in p.calls)
        val q = Port().also { it.marker = "other" }
        assertFalse(JournalRecoveryExecutor.recover(q, id, false))
        assertTrue(q.present)
        assertFalse("delete" in q.calls)
        assertFalse(JournalRecoveryExecutor.recover(Port(), "other", false))
    }
    @Test fun missingAndBlockedDoNotAuthorizeLivePromotion() {
        assertTrue(JournalRecoveryExecutor.recover(Port().also { it.present = false }, null, false))
        assertFalse(JournalRecoveryExecutor.recover(Port().also { it.present = false }, id, false))
        val p = Port()
        assertFalse(JournalRecoveryExecutor.recover(p, null, true))
        assertTrue(p.calls.isEmpty())
    }
    @Test fun invalidFramingRetainsJournal() {
        for (bytes in listOf(ByteArray(63), ByteArray(64), ByteArray(JournalRecoveryExecutor.MAX_JOURNAL_BYTES + 1), "z2345678-1234-1234-1234-123456789abc".encodeToByteArray() + ByteArray(28))) {
            val p = Port().also { it.bytes = bytes }
            assertFalse(JournalRecoveryExecutor.recover(p, null, false))
            assertEquals(listOf("exists", "journal"), p.calls)
            assertTrue(p.present)
        }
    }
    @Test fun failuresRetainRetryEvidence() {
        for (failure in listOf("exists", "journal", "marker", "write", "read", "delete")) {
            val p = Port().also { it.fail = failure }
            assertFalse(JournalRecoveryExecutor.recover(p, id, false))
            assertTrue(p.present)
            assertTrue(p.returned.all { b -> b.all { it == 0.toByte() } })
        }
        val p = Port().also { it.mismatch = true }
        assertFalse(JournalRecoveryExecutor.recover(p, id, false))
        assertFalse("delete" in p.calls)
        p.mismatch = false
        assertTrue(JournalRecoveryExecutor.recover(p, id, false))
        assertFalse(JournalRecoveryExecutor.recover(Port().also { it.stuckDelete = true }, id, false))
    }
    @Test fun transactionOwnsStageCallbackAndPromotion() {
        val gate = VaultMutationAdmission()
        val owner = JournalTransactionExecutor(gate)
        val p = Port().also { it.present = false; it.marker = "old" }
        p.callback = {
            assertTrue(owner.blocked)
            assertEquals(JournalTransactionResult.RECOVERY_UNKNOWN, owner.publish(p, id, ByteArray(28)))
        }
        assertEquals(JournalTransactionResult.SAVED, owner.publish(p, id, ByteArray(28) { 9 }))
        assertFalse(owner.blocked)
        assertFalse(gate.blocked)
        assertTrue(p.calls.indexOf("stage") < p.calls.indexOf("commit"))
        assertTrue(p.calls.indexOf("commit") < p.calls.indexOf("write"))
        assertFalse(p.present)
    }
    @Test fun transactionAmbiguityQuarantinesSharedAdmission() {
        for (failure in listOf("stage", "journal", "commit", "marker", "write", "read", "delete")) {
            val gate = VaultMutationAdmission()
            val owner = JournalTransactionExecutor(gate)
            val p = Port().also { it.present = false; it.marker = "old"; it.fail = failure }
            val result = owner.publish(p, id, ByteArray(28))
            assertEquals(if (failure in listOf("write", "read", "delete"))
                JournalTransactionResult.RECOVERY_COMMITTED else JournalTransactionResult.RECOVERY_UNKNOWN, result)
            assertTrue(gate.blocked)
            val calls = p.calls.size
            owner.publish(p, id, ByteArray(28))
            assertEquals(calls, p.calls.size)
        }
    }
    @Test fun transactionCancelUnknownAndMarkerMismatch() {
        for (decision in listOf(PersistenceCommit.CANCELED, PersistenceCommit.UNKNOWN)) {
            val gate = VaultMutationAdmission()
            val p = Port().also { it.present = false; it.marker = "old"; it.decision = decision }
            val result = JournalTransactionExecutor(gate).publish(p, id, ByteArray(28))
            assertEquals(if (decision == PersistenceCommit.CANCELED) JournalTransactionResult.CANCELED
                else JournalTransactionResult.RECOVERY_UNKNOWN, result)
            assertEquals(decision != PersistenceCommit.CANCELED, gate.blocked)
            assertTrue(p.present)
            assertFalse("write" in p.calls)
        }
        val gate = VaultMutationAdmission()
        val p = Port().also { it.present = false }
        p.callback = { p.decision = PersistenceCommit.UNKNOWN }
        assertEquals(JournalTransactionResult.RECOVERY_UNKNOWN,
            JournalTransactionExecutor(gate).publish(p, id, ByteArray(28)))
        assertTrue(gate.blocked)
    }

    @Test fun transactionRejectsUnverifiedStageAndUncertainAcknowledgment() {
        val stageGate = VaultMutationAdmission()
        val stage = Port().also { it.present = false; it.journalMismatch = true }
        assertEquals(JournalTransactionResult.RECOVERY_UNKNOWN,
            JournalTransactionExecutor(stageGate).publish(stage, id, ByteArray(28)))
        assertFalse("commit" in stage.calls)
        assertTrue(stageGate.blocked)
        for (decision in listOf(PersistenceCommit.CANCELED, PersistenceCommit.UNKNOWN, PersistenceCommit.COMMITTED)) {
            val gate = VaultMutationAdmission()
            val p = Port().also { it.present = false; it.marker = id; it.decision = decision }
            // Force a different marker even after a nominal COMMITTED callback.
            if (decision == PersistenceCommit.COMMITTED) p.callback = { p.marker = "other"; p.decision = PersistenceCommit.UNKNOWN }
            assertEquals(JournalTransactionResult.RECOVERY_UNKNOWN,
                JournalTransactionExecutor(gate).publish(p, id, ByteArray(28)))
            assertTrue(gate.blocked)
            assertFalse("write" in p.calls)
        }
        val invalid = Port().also { it.present = false }
        assertEquals(JournalTransactionResult.INVALID_INPUT,
            JournalTransactionExecutor(VaultMutationAdmission()).publish(invalid, "invalid", ByteArray(28)))
        assertTrue(invalid.calls.isEmpty())
    }

    @Test fun interruptedJournalWriteBlocksBeforeAnyReadOrMetadataCallback() {
        val staged = Port().also { it.present = false; it.pendingOnStage = true }
        val stagedGate = VaultMutationAdmission()
        assertEquals(JournalTransactionResult.RECOVERY_UNKNOWN,
            JournalTransactionExecutor(stagedGate).publish(staged, id, ByteArray(28)))
        assertTrue(stagedGate.blocked)
        assertEquals(listOf("exists", "stage"), staged.calls)
        for (present in listOf(false, true)) {
            val p = Port().also { it.present = present; it.pendingWrite = true }
            assertFalse(JournalRecoveryExecutor.recover(p, null, false))
            assertTrue(p.calls.isEmpty())
            val gate = VaultMutationAdmission()
            assertEquals(JournalTransactionResult.RECOVERY_UNKNOWN,
                JournalTransactionExecutor(gate).publish(p, id, ByteArray(28)))
            assertTrue(gate.blocked)
            assertTrue(p.calls.isEmpty())
            assertTrue(p.pendingWrite)
        }
    }

}
