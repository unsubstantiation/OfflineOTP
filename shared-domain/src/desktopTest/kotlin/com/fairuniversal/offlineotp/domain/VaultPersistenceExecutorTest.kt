package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class VaultPersistenceExecutorTest {
    private val crypto = VaultCryptoEngine(JcaVaultCrypto())
    private val key = ByteArray(16) { 1 }
    private val replacementKey = ByteArray(16) { 2 }
    private class Store(var bytes: ByteArray? = null) : PersistenceByteStore {
        var before = false; var after = false; var corrupt = false; var pending = false
        var reads = 0; var writes = 0; var onRead: (() -> Unit)? = null
        var failExists = false; var failPending = false
        override fun exists(): PersistenceFlag { check(!failExists); return PersistenceFlag(bytes != null) }
        override fun hasPending(): PersistenceFlag { check(!failPending); return PersistenceFlag(pending) }
        override fun read(): ByteArray { reads++; onRead?.invoke(); return checkNotNull(bytes).copyOf() }
        override fun writeAtomic(bytes: ByteArray) {
            writes++; check(!before)
            this.bytes = bytes.copyOf().also { if (corrupt) it[it.lastIndex]++ }
            check(!after)
        }
    }
    @Test fun objectValuedQueriesKeepFalseDistinctFromFailureAndFailClosed() {
        val engine = VaultPersistenceExecutor(crypto)
        val live = Store(); val backup = Store()
        assertFalse(live.exists().value)
        assertFalse(live.hasPending().value)
        assertTrue(engine.canInitialize(live, backup))
        live.failExists = true
        assertFails { live.exists() }
        assertFalse(engine.canInitialize(live, backup))
        live.failExists = false; backup.failPending = true
        assertFails { backup.hasPending() }
        assertFalse(engine.canInitialize(live, backup))
        assertFalse(commit(engine, live, backup, init = true).saved)
        assertEquals(0, live.writes)
        assertEquals(0, backup.writes)
    }

    private fun sealed(key: ByteArray = this.key) = crypto.sealRandom("[]".encodeToByteArray(), key)
    private fun commit(engine: VaultPersistenceExecutor, live: Store, backup: Store, candidate: ByteArray = sealed(),
        expected: ByteArray? = live.bytes?.copyOf(), keep: Boolean = false, init: Boolean = false,
        key: ByteArray = this.key, previous: ByteArray? = null, document: String = "[]") =
        engine.commit(live, backup, candidate, key, document, expected, previous, keep, init)

    @Test fun settingsPublicationFailureQuarantinesWithoutTouchingPromotedOrRollbackBytes() {
        val engine = VaultPersistenceExecutor(crypto)
        val live = Store(sealed()); val backup = Store()
        val prior = checkNotNull(live.bytes).copyOf()
        val candidate = sealed()
        var publications = 0
        val publication = object : VaultSettingsPublication {
            override fun publish() {
                publications++
                assertContentEquals(candidate, live.bytes)
                assertContentEquals(prior, backup.bytes)
                error("private path")
            }
        }
        val failure = engine.commit(live, backup, candidate, key, "[]", prior, null, true, false, publication)
        assertEquals(PersistenceExecutionFailure.RECOVERY_REQUIRED, failure.failure)
        assertTrue(engine.recoveryRequired)
        assertEquals(1, publications)
        assertContentEquals(prior, backup.bytes)
        assertContentEquals(candidate, live.bytes)
        val writes = live.writes
        assertFalse(engine.commit(live, backup, sealed(), key, "[]", candidate, null, true, false, publication).saved)
        assertFalse(engine.backup(live, backup, key).saved)
        assertEquals(1, publications)
        assertEquals(writes, live.writes)
        assertContentEquals(prior, backup.bytes)
    }
    @Test fun publicationRunsOnlyAfterExactPromotionReadbackAndNeverOnConflictOrFailure() {
        for (failWrite in listOf(false, true)) {
            val engine = VaultPersistenceExecutor(crypto)
            val live = Store().apply { corrupt = failWrite }
            val backup = Store()
            val candidate = sealed()
            var publications = 0
            val publication = object : VaultSettingsPublication {
                override fun publish() { publications++; assertContentEquals(candidate, live.bytes) }
            }
            val result = engine.commit(live, backup, candidate, key, "[]", null, null, false, true, publication)
            assertEquals(!failWrite, result.saved)
            assertEquals(if (failWrite) 0 else 1, publications)
            assertFalse(engine.commit(live, backup, candidate, key, "[]", null, null, false, true, publication).saved)
            assertEquals(if (failWrite) 0 else 1, publications)
        }
    }

    @Test fun initializationVerifiesExactCandidateAndRejectsExistingRecoveryArtifacts() {
        val engine = VaultPersistenceExecutor(crypto); val live = Store(); val backup = Store()
        assertFalse(commit(engine, live, backup, sealed(replacementKey), init = true).saved)
        assertFalse(commit(engine, live, backup, document = "[{}]", init = true).saved)
        assertEquals(0, live.writes)
        backup.pending = true
        assertFalse(engine.canInitialize(live, backup)); assertFalse(commit(engine, live, backup, init = true).saved)
        backup.pending = false
        assertFalse(commit(engine, live, backup, init = true).saved) // Quarantine is sticky for this owner.
        assertTrue(commit(VaultPersistenceExecutor(crypto), live, backup, init = true).saved)
        assertFalse(commit(engine, live, backup, init = true).saved)
        assertEquals(1, live.writes)
    }
    @Test fun rekeyPreservesExactPriorBeforePromotionAndRequiresBothKeys() {
        val original = sealed(); val live = Store(original); val backup = Store(); val engine = VaultPersistenceExecutor(crypto)
        val candidate = sealed(replacementKey)
        assertFalse(commit(engine, live, backup, candidate, keep = true, key = replacementKey).saved)
        assertEquals(0, backup.writes)
        assertTrue(commit(engine, live, backup, candidate, keep = true, key = replacementKey, previous = key).saved)
        assertContentEquals(original, backup.bytes); assertContentEquals(candidate, live.bytes)
        assertContentEquals("[]".encodeToByteArray(), crypto.open(live.bytes!!, replacementKey, byteArrayOf()))
    }
    @Test fun backupFailureBeforeOrAfterAcknowledgmentNeverPromotesAndQuarantines() {
        for (after in listOf(false, true)) {
            val prior = sealed(); val live = Store(prior); val backup = Store().also { it.before = !after; it.after = after }
            val engine = VaultPersistenceExecutor(crypto)
            assertEquals(PersistenceExecutionFailure.BACKUP_FAILED, commit(engine, live, backup, keep = true).failure)
            assertContentEquals(prior, live.bytes); assertEquals(0, live.writes)
            assertTrue(engine.recoveryRequired)
            assertEquals(PersistenceExecutionFailure.RECOVERY_REQUIRED, commit(engine, live, backup).failure)
        }
    }
    @Test fun promotionBeforeAfterAndCorruptReadbackNeverRollBackOrPermitAnotherWrite() {
        for (mode in 0..2) {
            val prior = sealed(); val live = Store(prior); val backup = Store(); val candidate = sealed()
            live.before = mode == 0; live.after = mode == 1; live.corrupt = mode == 2
            val engine = VaultPersistenceExecutor(crypto)
            assertEquals(PersistenceExecutionFailure.RECOVERY_REQUIRED, commit(engine, live, backup, candidate, keep = true).failure)
            assertContentEquals(prior, backup.bytes); assertEquals(1, live.writes)
            assertFalse(commit(engine, live, backup).saved); assertEquals(1, live.writes)
            if (mode == 1) assertContentEquals(candidate, live.bytes)
            live.before = false; live.after = false; live.corrupt = false
            assertTrue(engine.restore(live, backup, key).saved); assertFalse(engine.recoveryRequired)
            assertContentEquals(prior, live.bytes); assertContentEquals(prior, backup.bytes)
        }
    }
    @Test fun conflictsAndInvalidDocumentsNeverWriteAndRestoreRequiresAuthentication() {
        val live = Store(sealed()); val backup = Store(sealed()); val engine = VaultPersistenceExecutor(crypto)
        assertEquals(PersistenceExecutionFailure.CONFLICT, commit(engine, live, backup, expected = sealed()).failure)
        assertFalse(commit(engine, live, backup, candidate = crypto.sealRandom("{}".encodeToByteArray(), key), document = "{}").saved)
        assertFalse(engine.restore(live, backup, replacementKey).saved)
        assertEquals(0, live.writes); assertEquals(0, backup.writes)
        assertTrue(engine.backup(live, backup, key).saved); assertContentEquals(live.bytes, backup.bytes)
    }
    @Test fun rereadDetectsChangedLiveBytesAfterBackupAndKeepsRecoveryBytes() {
        val prior = sealed(); val live = Store(prior); val backup = Store(); val engine = VaultPersistenceExecutor(crypto)
        live.onRead = { if (live.reads == 2) live.bytes = sealed() }
        assertEquals(PersistenceExecutionFailure.CONFLICT, commit(engine, live, backup, keep = true).failure)
        assertContentEquals(prior, backup.bytes); assertEquals(0, live.writes)
    }
    @Test fun restartWithOrphanBlocksWritesWithoutOverwritingRecoveryBytes() {
        val prior = sealed(); val live = Store(prior).also { it.pending = true }; val backup = Store(prior)
        val engine = VaultPersistenceExecutor(crypto)
        assertFalse(commit(engine, live, backup).saved)
        assertFalse(engine.backup(live, backup, key).saved)
        assertFalse(engine.restore(live, backup, key).saved)
        assertTrue(engine.recoveryRequired)
        assertEquals(0, live.writes); assertEquals(0, backup.writes)
        assertContentEquals(prior, live.bytes); assertContentEquals(prior, backup.bytes)
    }
    @Test fun portableHeaderIsAuthenticatedAndBorrowedInputsStayIntact() {
        val header = VaultProtocol().makeVaultHeader("pbkdf2", ByteArray(16), 0, 1, 0).header!!
        val candidate = header.bytes() + crypto.seal("[]".encodeToByteArray(), key, ByteArray(12), header.bytes())
        val copy = candidate.copyOf(); val keyCopy = key.copyOf(); val live = Store(); val backup = Store()
        assertTrue(commit(VaultPersistenceExecutor(crypto), live, backup, candidate, init = true).saved)
        assertContentEquals(copy, candidate); assertContentEquals(keyCopy, key)
        val tampered = candidate.copyOf().also { it[24]++ }
        assertFalse(commit(VaultPersistenceExecutor(crypto), Store(), Store(), tampered, init = true).saved)
    }
}
