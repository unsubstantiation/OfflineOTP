package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class VaultPersistenceExecutorTest {
    private val crypto = VaultCryptoEngine(JcaVaultCrypto())
    private val key = ByteArray(32) { 1 }
    private val replacementKey = ByteArray(32) { 2 }
    private val header = assertNotNull(VaultProtocol().makeVaultHeader(ByteArray(16), 32, 1, 1).header).bytes()
    private class Store(var bytes: ByteArray? = null) : PersistenceByteStore {
        var before = false; var after = false; var corrupt = false; var pending = false
        var reads = 0; var writes = 0; var onRead: (() -> Unit)? = null
        val ownedReads = mutableListOf<ByteArray>()
        var failExists = false; var failPending = false
        override fun exists(): PersistenceFlag { check(!failExists); return PersistenceFlag(bytes != null) }
        override fun hasPending(): PersistenceFlag { check(!failPending); return PersistenceFlag(pending) }
        override fun read(): ByteArray { reads++; onRead?.invoke(); return checkNotNull(bytes).copyOf().also { ownedReads.add(it) } }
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

    private fun sealed(key: ByteArray = this.key, document: String = "[]"): ByteArray {
        val result = VaultContainerCrypto(crypto).seal(document.encodeToByteArray(), key, header)
        return try { assertNotNull(result.bytes()) } finally { result.destroy() }
    }
    private fun document(bytes: ByteArray?, key: ByteArray): String? = VaultContainerCrypto(crypto).open(assertNotNull(bytes), key).let { opened ->
        opened.bytes()?.decodeToString().also { opened.destroy() }
    }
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
        assertEquals("[]", document(live.bytes, replacementKey))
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
        assertFalse(commit(engine, live, backup, candidate = sealed(document = "{}"), document = "{}").saved)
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
        val candidate = sealed()
        val copy = candidate.copyOf(); val keyCopy = key.copyOf(); val live = Store(); val backup = Store()
        assertTrue(commit(VaultPersistenceExecutor(crypto), live, backup, candidate, init = true).saved)
        assertContentEquals(copy, candidate); assertContentEquals(keyCopy, key)
        val tampered = candidate.copyOf().also { it[24]++ }
        assertFalse(commit(VaultPersistenceExecutor(crypto), Store(), Store(), tampered, init = true).saved)
    }
    private fun operations(executor: VaultPersistenceExecutor): VaultPasswordOperations {
        val passwords = VaultPasswordCredentials(object : VaultPasswordDerivation {
            override fun argon2id(password: String, salt: ByteArray, memoryKiB: Int, iterations: Int, parallelism: Int): ByteArray {
                val digest = crypto.sha256(password.encodeToByteArray() + salt)
                return try { digest + digest } finally { digest.fill(0) }
            }
        })
        return VaultPasswordOperations(crypto, passwords, executor)
    }
    private class Publication(private val action: () -> Unit = {}) : VaultSettingsPublication {
        var calls = 0
        override fun publish() { calls++; action() }
    }
    @Test fun wholeCreateAndRekeyPublishAfterReadbackAndTransferOnlySuccessfulKey() {
        val executor = VaultPersistenceExecutor(crypto); val owner = operations(executor)
        val live = Store(); val backup = Store()
        val created = owner.create("old", "[]", live, backup, Publication { assertTrue(live.reads > 0); assertNotNull(live.bytes) })
        assertNull(created.failure); assertNull(created.keyBytes())
        val before = assertNotNull(live.bytes).copyOf()
        val publication = Publication { assertContentEquals(before, backup.bytes); assertTrue(live.reads >= 4) }
        val changed = owner.rekey("old", "new", live, backup, publication)
        assertNull(changed.failure); assertNull(changed.readFailure); assertEquals("[]", changed.document)
        val newKey = assertNotNull(changed.keyBytes())
        val opened = VaultContainerCrypto(crypto).open(assertNotNull(live.bytes), newKey)
        assertContentEquals("[]".encodeToByteArray(), opened.bytes()); opened.destroy(); newKey.fill(0)
        assertTrue(assertNotNull(changed.keyBytes()).any { it != 0.toByte() })
        changed.destroy(); changed.destroy(); assertNull(changed.keyBytes()); assertEquals(1, publication.calls)
    }
    @Test fun wholeRekeyWrongPasswordDoesNotPrepareBackupOrPublish() {
        val owner = operations(VaultPersistenceExecutor(crypto)); val live = Store(); val backup = Store()
        owner.create("old", "[]", live, backup, Publication())
        val before = assertNotNull(live.bytes).copyOf(); val writes = live.writes; val pub = Publication()
        val rejected = owner.rekey("wrong", "new", live, backup, pub)
        assertEquals(PersistenceReadFailure.AUTHENTICATION_FAILED, rejected.readFailure)
        assertNull(rejected.keyBytes()); assertEquals(0, pub.calls); assertEquals(0, backup.writes)
        assertEquals(writes, live.writes); assertContentEquals(before, live.bytes)
    }
    @Test fun wholeOperationPublicationFailureQuarantinesSharedPersistenceAndPreservesBothFiles() {
        val executor = VaultPersistenceExecutor(crypto); val owner = operations(executor); val live = Store(); val backup = Store()
        owner.create("old", "[]", live, backup, Publication())
        val before = assertNotNull(live.bytes).copyOf()
        val failed = owner.rekey("old", "new", live, backup, Publication { error("settings acknowledgment lost") })
        assertEquals(PersistenceExecutionFailure.RECOVERY_REQUIRED, failed.failure); assertNull(failed.keyBytes())
        assertTrue(executor.recoveryRequired); assertContentEquals(before, backup.bytes); assertFalse(before.contentEquals(live.bytes))
        val writes = live.writes
        assertEquals(PersistenceExecutionFailure.RECOVERY_REQUIRED, owner.create("x", "[]", live, backup, Publication()).failure)
        assertEquals(PersistenceExecutionFailure.RECOVERY_REQUIRED, owner.rekey("new", "other", live, backup, Publication()).failure)
        assertEquals(writes, live.writes); assertFalse(executor.backup(live, backup, ByteArray(32)).saved)
    }
    @Test fun wholeRekeyBackupFailureAndAmbiguousPromotionNeverPublish() {
        for (backupFailure in listOf(true, false)) {
            val executor = VaultPersistenceExecutor(crypto); val owner = operations(executor); val live = Store(); val backup = Store()
            owner.create("old", "[]", live, backup, Publication())
            val before = assertNotNull(live.bytes).copyOf(); val pub = Publication()
            if (backupFailure) backup.before = true else live.after = true
            val result = owner.rekey("old", "new", live, backup, pub)
            assertEquals(PersistenceExecutionFailure.RECOVERY_REQUIRED, result.failure); assertNull(result.keyBytes())
            assertEquals(0, pub.calls); assertTrue(executor.recoveryRequired)
            if (backupFailure) assertContentEquals(before, live.bytes) else assertContentEquals(before, backup.bytes)
        }
    }
    @Test fun wholeOperationsRejectInvalidInputAndChangedExpectedCurrentWithoutPublication() {
        val executor = VaultPersistenceExecutor(crypto); val owner = operations(executor); val live = Store(); val backup = Store(); val pub = Publication()
        assertEquals(PersistenceExecutionFailure.INVALID_INPUT, owner.create("", "[]", live, backup, pub).failure)
        assertEquals(PersistenceExecutionFailure.INVALID_INPUT, owner.create("old", "bad document", live, backup, pub).failure)
        assertEquals(0, live.writes); assertEquals(0, pub.calls)
        owner.create("old", "[]", live, backup, Publication())
        assertEquals(PersistenceExecutionFailure.ALREADY_EXISTS, owner.create("", "bad", live, backup, pub).failure)
        live.reads = 0
        live.onRead = { if (live.reads == 2) live.bytes = assertNotNull(live.bytes).copyOf().also { it[it.lastIndex]++ } }
        val result = owner.rekey("old", "new", live, backup, pub)
        assertEquals(PersistenceExecutionFailure.CONFLICT, result.failure); assertNull(result.keyBytes())
        assertEquals(0, pub.calls); assertEquals(0, backup.writes); assertFalse(executor.recoveryRequired)
    }
    @Test fun operationSavePreservesContainerHeaderAndSharesPromotionQuarantine() {
        val executor = VaultPersistenceExecutor(crypto); val owner = operations(executor); val live = Store(); val backup = Store()
        owner.create("old", "[]", live, backup, Publication())
        val changed = owner.rekey("old", "new", live, backup, Publication())
        val newKey = assertNotNull(changed.keyBytes()); changed.destroy()
        val header = assertNotNull(live.bytes).copyOfRange(0, 40)
        assertTrue(owner.save("[ ]", newKey, live, backup).saved)
        assertContentEquals(header, assertNotNull(live.bytes).copyOfRange(0, 40))
        val opened = VaultContainerCrypto(crypto).open(assertNotNull(live.bytes), newKey)
        assertContentEquals("[ ]".encodeToByteArray(), opened.bytes()); opened.destroy()
        val before = assertNotNull(live.bytes).copyOf()
        assertEquals(PersistenceExecutionFailure.AUTHENTICATION_FAILED, owner.save("[]", ByteArray(32), live, backup).failure)
        assertContentEquals(before, live.bytes)
        live.after = true
        assertFalse(owner.save("[]", newKey, live, backup).saved); assertTrue(executor.recoveryRequired)
        assertEquals(PersistenceExecutionFailure.RECOVERY_REQUIRED, owner.save("[]", newKey, live, backup).failure)
        assertEquals(PersistenceExecutionFailure.RECOVERY_REQUIRED, owner.rekey("new", "other", live, backup, Publication()).failure)
        newKey.fill(0)
    }
    @Test fun operationSaveRejectsConflictsWithoutWriting() {
        val executor = VaultPersistenceExecutor(crypto); val owner = operations(executor)
        val live = Store(sealed()); val backup = Store()
        assertTrue(owner.save("[ ]", key, live, backup).saved)
        assertEquals("[ ]", document(live.bytes, key))
        live.reads = 0
        live.onRead = { if (live.reads == 2) live.bytes = assertNotNull(live.bytes).copyOf().also { it[it.lastIndex]++ } }
        val writes = live.writes
        assertEquals(PersistenceExecutionFailure.CONFLICT, owner.save("[]", key, live, backup).failure)
        assertEquals(writes, live.writes); assertEquals(0, backup.writes)
    }
    @Test fun keyOpenOwnsReadsAndValidationWithoutChangingStorage() {
        val owner = operations(VaultPersistenceExecutor(crypto))
        val container = sealed()
        val store = Store(container); val before = container.copyOf()
        val opened = owner.openWithKey(key, store)
        assertNull(opened.failure); assertEquals("[]", opened.document)
        val wrong = owner.openWithKey(replacementKey, store)
        assertEquals(PersistenceReadFailure.AUTHENTICATION_FAILED, wrong.failure); assertNull(wrong.document)
        assertEquals(0, store.writes); assertContentEquals(before, store.bytes)
        assertEquals(PersistenceReadFailure.MISSING, owner.openWithKey(key, Store()).failure)
        assertEquals(PersistenceReadFailure.IO_FAILURE, owner.openWithKey(key, Store(container).apply { onRead = { error("read failed") } }).failure)
        assertEquals(PersistenceReadFailure.CORRUPT, owner.openWithKey(key, Store(sealed(document = "not JSON"))).failure)
    }
    @Test fun operationSnapshotReturnsExactAuthenticatedFileWithIndependentDestroyableCopies() {
        val owner = operations(VaultPersistenceExecutor(crypto)); val live = Store(); val backup = Store()
        owner.create("old", "[]", live, backup, Publication())
        val changed = owner.rekey("old", "new", live, backup, Publication())
        val newKey = assertNotNull(changed.keyBytes()); changed.destroy()
        val before = assertNotNull(live.bytes).copyOf(); val writes = live.writes
        val snapshot = owner.snapshot(newKey, live)
        assertNull(snapshot.failure); assertContentEquals(before, snapshot.bytes())
        val copy = assertNotNull(snapshot.bytes()); copy.fill(0); assertContentEquals(before, snapshot.bytes())
        snapshot.destroy(); snapshot.destroy(); assertNull(snapshot.bytes())
        assertEquals(writes, live.writes); assertContentEquals(before, live.bytes); newKey.fill(0)
    }
    @Test fun snapshotRejectsForeignBytesWrongKeyMalformedDocumentsAndIoWithoutCiphertextOutput() {
        val owner = operations(VaultPersistenceExecutor(crypto))
        val notAVault = owner.snapshot(key, Store(ByteArray(80) { 7 }))
        assertEquals(PersistenceReadFailure.CORRUPT, notAVault.failure); assertNull(notAVault.bytes())
        for (document in listOf("[]", "not JSON")) {
            val live = Store(sealed(document = document))
            val wrong = owner.snapshot(replacementKey, live)
            assertEquals(PersistenceReadFailure.AUTHENTICATION_FAILED, wrong.failure); assertNull(wrong.bytes())
            if (document != "[]") {
                val malformed = owner.snapshot(key, live)
                assertEquals(PersistenceReadFailure.CORRUPT, malformed.failure); assertNull(malformed.bytes())
            }
            assertEquals(0, live.writes)
        }
        val io = owner.snapshot(key, Store().apply { onRead = { error("IO unavailable") } })
        assertEquals(PersistenceReadFailure.IO_FAILURE, io.failure); assertNull(io.bytes())
    }
    @Test fun filePasswordOpenValidatesDocumentBeforeTransferringKeyAndNeverReturnsAPartialResult() {
        val owner = operations(VaultPersistenceExecutor(crypto)); val live = Store(); val backup = Store()
        owner.create("password", "[]", live, backup, Publication())
        val opened = owner.openPassword("password", live)
        assertNull(opened.readFailure); assertEquals("[]", opened.document)
        val newKey = assertNotNull(opened.keyBytes()); opened.destroy()
        val wrong = owner.openPassword("wrong", live)
        assertEquals(PersistenceReadFailure.AUTHENTICATION_FAILED, wrong.readFailure); assertNull(wrong.keyBytes()); assertNull(wrong.document)
        val descriptor = assertNotNull(live.bytes).copyOfRange(0, 40)
        val malformed = VaultContainerCrypto(crypto).seal("not JSON".encodeToByteArray(), newKey, descriptor)
        live.bytes = assertNotNull(malformed.bytes()); malformed.destroy()
        val rejected = owner.openPassword("password", live)
        assertEquals(PersistenceReadFailure.CORRUPT, rejected.readFailure); assertNull(rejected.keyBytes()); assertNull(rejected.document)
        newKey.fill(0)
        assertEquals(PersistenceReadFailure.MISSING, owner.openPassword("password", Store()).readFailure)
        live.onRead = { error("unreadable file") }
        assertEquals(PersistenceReadFailure.IO_FAILURE, owner.openPassword("password", live).readFailure)
        assertEquals(PersistenceReadFailure.AUTHENTICATION_FAILED, owner.openPassword("", live).readFailure)
    }
    @Test fun opaqueSaveVerifiesExactDocumentPreservesHeaderAndQuarantinesAmbiguousWrites() {
        val raw = ByteArray(32) { 9 }
        var different = false
        val owned = mutableListOf<ByteArray>()
        val key = object : VaultKeyEncryption {
            override fun portableKeySize(): Int = raw.size
            override fun open(nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray {
                val sealed = nonce + ciphertext
                return try { crypto.open(sealed, raw, aad) } finally { sealed.fill(0) }
            }
            override fun seal(plaintext: ByteArray, aad: ByteArray): VaultKeySealResult {
                val nonce = crypto.random(12)
                val sealed = crypto.seal(if (different) "[] ".encodeToByteArray() else plaintext, raw, nonce, aad)
                val ciphertext = sealed.copyOfRange(12, sealed.size); sealed.fill(0)
                owned.add(nonce); owned.add(ciphertext)
                return VaultKeySealResult(nonce, ciphertext)
            }
        }
        run {
            val executor = VaultPersistenceExecutor(crypto)
            val live = Store(sealed(raw)); val backup = Store(); val prior = live.bytes!!.copyOf()
            different = true
            assertEquals(PersistenceExecutionFailure.AUTHENTICATION_FAILED, executor.saveWithKey("[ ]", key, live, backup).failure)
            assertContentEquals(prior, live.bytes); assertEquals(0, live.writes)
            different = false
            assertTrue(executor.saveWithKey("[ ]", key, live, backup).saved)
            assertContentEquals(header, live.bytes!!.copyOfRange(0, 40))
            live.after = true
            assertEquals(PersistenceExecutionFailure.RECOVERY_REQUIRED, executor.saveWithKey("[]", key, live, backup).failure)
            assertTrue(executor.recoveryRequired)
            val writes = live.writes
            assertEquals(PersistenceExecutionFailure.RECOVERY_REQUIRED, executor.saveWithKey("[]", key, live, backup).failure)
            assertEquals(writes, live.writes)
        }
        val live = Store(sealed(raw)); val backup = Store()
        assertTrue(owned.all { bytes -> bytes.all { it == 0.toByte() } })
        val executor = VaultPersistenceExecutor(crypto)
        backup.pending = true
        val writes = live.writes
        assertEquals(PersistenceExecutionFailure.RECOVERY_REQUIRED, executor.saveWithKey("[]", key, live, backup).failure)
        assertEquals(writes, live.writes); assertTrue(executor.recoveryRequired)
    }

    @Test fun journalKeyChangeOwnsInitializationRekeyBackupAndExactCandidate() {
        val id = "12345678-1234-1234-1234-123456789abc"
        fun capability(raw: ByteArray, different: Boolean = false) = object : VaultKeyEncryption {
            override fun portableKeySize() = raw.size
            override fun open(nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray) = crypto.open(nonce + ciphertext, raw, aad)
            override fun seal(plaintext: ByteArray, aad: ByteArray): VaultKeySealResult {
                val nonce = crypto.random(12)
                val sealed = crypto.seal(if (different) "[] ".encodeToByteArray() else plaintext, raw, nonce, aad)
                return try { VaultKeySealResult(nonce, sealed.copyOfRange(12, sealed.size)) } finally { sealed.fill(0) }
            }
        }
        val old = capability(key); val new = capability(replacementKey)
        val live = Store(); val backup = Store()
        var pending: ByteArray? = null
        var marker = ""
        var callbacks = 0
        val journal = object : JournalTransactionPort {
            override fun journalExists() = pending != null
            override fun readJournal() = checkNotNull(pending).copyOf()
            override fun writeJournal(bytes: ByteArray) { pending = bytes.copyOf() }
            override fun committedId() = marker
            override fun commitMetadata(transactionId: String): PersistenceCommit {
                callbacks++; marker = transactionId; return PersistenceCommit.COMMITTED
            }
            override fun writeVault(ciphertext: ByteArray) = live.writeAtomic(ciphertext)
            override fun readVault() = live.read()
            override fun deleteJournal() { pending = null }
        }
        var gate = VaultMutationAdmission()
        var owner = VaultPersistenceExecutor(crypto, gate)
        var transactions = JournalTransactionExecutor(gate)
        fun change(init: Boolean, previous: VaultKeyDecryption? = old, next: VaultKeyEncryption = new,
            header: ByteArray = this.header) = owner.changeKeyWithJournal(init, "[ ]", previous, next, header,
                live, backup, transactions, journal, id)
        assertNull(change(true, next = old).failure)
        assertEquals("[ ]", VaultOpenExecutor().openWithKey(live, old).document)
        assertEquals(PersistenceExecutionFailure.ALREADY_EXISTS, change(true).failure)
        val prior = live.bytes!!.copyOf()
        assertEquals(PersistenceExecutionFailure.AUTHENTICATION_FAILED, change(false, previous = new).failure)
        assertEquals(0, backup.writes)
        assertEquals(PersistenceExecutionFailure.AUTHENTICATION_FAILED,
            change(false, next = capability(replacementKey, true)).failure)
        assertEquals(0, backup.writes)
        backup.corrupt = true
        assertEquals(PersistenceExecutionFailure.BACKUP_FAILED, change(false).failure)
        assertEquals(1, callbacks)
        assertContentEquals(prior, live.bytes)
        assertTrue(gate.blocked)
        assertEquals(PersistenceExecutionFailure.RECOVERY_REQUIRED, change(false).failure)
        assertEquals(PersistenceExecutionFailure.RECOVERY_REQUIRED, owner.saveWithKey("[]", old, live, backup).failure)
        // Simulated reconstructed owner, only after independently authenticating the live vault.
        assertEquals("[ ]", VaultOpenExecutor().openWithKey(live, old).document)
        gate = VaultMutationAdmission()
        owner = VaultPersistenceExecutor(crypto, gate)
        transactions = JournalTransactionExecutor(gate)
        backup.corrupt = false
        backup.onRead = { live.bytes = sealed() }
        assertEquals(PersistenceExecutionFailure.CONFLICT, change(false).failure)
        assertEquals(1, callbacks)
        backup.onRead = null
        live.bytes = prior.copyOf()
        val rekeyed = assertNotNull(VaultProtocol().makeVaultHeader(ByteArray(16) { 5 }, 32, 1, 1).header).bytes()
        assertNull(change(false, header = rekeyed).failure)
        assertContentEquals(prior, backup.bytes)
        assertEquals("[ ]", VaultOpenExecutor().openWithKey(live, new).document)
        assertContentEquals(rekeyed, live.bytes!!.copyOfRange(0, 40))
        assertEquals(PersistenceExecutionFailure.INVALID_INPUT, change(false, previous = new, next = old, header = ByteArray(40)).failure)
        assertEquals(2, callbacks)
        assertTrue(live.ownedReads.all { b -> b.all { it == 0.toByte() } })
    }

    @Test fun opaqueSnapshotValidatesWholeDocumentAndTransfersOnlySuccessfulCiphertext() {
        val opaque = object : VaultKeyDecryption {
            override fun portableKeySize() = key.size
            override fun open(nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray) = crypto.open(nonce + ciphertext, key, aad)
        }
        val store = Store(sealed(document = "[ ]"))
        val executor = VaultSnapshotExecutor()
        val copy = executor.snapshotWithKey(store, opaque)
        assertContentEquals(store.bytes, copy)
        assertTrue(copy.any { it != 0.toByte() })
        copy.fill(0)
        for (bytes in listOf(ByteArray(80) { 7 }, sealed(document = "not a document"), sealed().also { it[it.lastIndex]++ })) {
            store.bytes = bytes
            store.ownedReads.clear()
            assertFails { executor.snapshotWithKey(store, opaque) }
            assertTrue(store.ownedReads.all { b -> b.all { it == 0.toByte() } })
            assertEquals(0, store.writes)
        }
    }

    @Test fun journalRekeyBackupUncertaintyRevokesAllWritersWithoutMetadataSideEffects() {
        val opaque = object : VaultKeyEncryption {
            override fun portableKeySize() = key.size
            override fun open(nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray) = crypto.open(nonce + ciphertext, key, aad)
            override fun seal(plaintext: ByteArray, aad: ByteArray): VaultKeySealResult {
                val nonce = crypto.random(12)
                val sealed = crypto.seal(plaintext, key, nonce, aad)
                return try { VaultKeySealResult(nonce, sealed.copyOfRange(12, sealed.size)) } finally { sealed.fill(0) }
            }
        }
        for (mode in listOf("before", "after", "corrupt", "read", "pending-live", "pending-backup")) {
            val gate = VaultMutationAdmission()
            val owner = VaultPersistenceExecutor(crypto, gate)
            val transactions = JournalTransactionExecutor(gate)
            val original = sealed()
            val live = Store(original.copyOf())
            val backup = Store().also {
                it.before = mode == "before"; it.after = mode == "after"; it.corrupt = mode == "corrupt"
                if (mode == "read") it.onRead = { error("ambiguous backup read") }
                if (mode == "pending-live") it.onRead = { live.pending = true }
                if (mode == "pending-backup") {
                    val target = it
                    it.onRead = { target.pending = true }
                }
            }
            var journalCalls = 0
            val journal = object : JournalTransactionPort {
                fun unexpected(): Nothing { journalCalls++; error("Metadata/journal side effect") }
                override fun journalExists(): Boolean = unexpected()
                override fun readJournal(): ByteArray = unexpected()
                override fun committedId(): String = unexpected()
                override fun writeVault(ciphertext: ByteArray): Unit = unexpected()
                override fun readVault(): ByteArray = unexpected()
                override fun deleteJournal(): Unit = unexpected()
                override fun writeJournal(bytes: ByteArray): Unit = unexpected()
                override fun commitMetadata(transactionId: String): PersistenceCommit = unexpected()
            }
            fun rekey() = owner.changeKeyWithJournal(false, null, opaque, opaque, header, live, backup,
                transactions, journal, "12345678-1234-1234-1234-123456789abc")
            assertEquals(if (mode.startsWith("pending-")) PersistenceExecutionFailure.RECOVERY_REQUIRED
                else PersistenceExecutionFailure.BACKUP_FAILED, rekey().failure)
            assertTrue(gate.blocked)
            assertTrue(transactions.blocked)
            assertContentEquals(original, live.bytes)
            assertEquals(0, live.writes)
            val reads = live.reads
            val backupWrites = backup.writes
            assertEquals(PersistenceExecutionFailure.RECOVERY_REQUIRED, rekey().failure)
            assertEquals(PersistenceExecutionFailure.RECOVERY_REQUIRED, owner.saveWithKey("[]", opaque, live, backup).failure)
            assertFalse(owner.canInitialize(live, backup))
            assertEquals(reads, live.reads)
            assertEquals(backupWrites, backup.writes)
            assertEquals(0, journalCalls)
            assertTrue(live.ownedReads.all { b -> b.all { it == 0.toByte() } })
        }
    }

}
