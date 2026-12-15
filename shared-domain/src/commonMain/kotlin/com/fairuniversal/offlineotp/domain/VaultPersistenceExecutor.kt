package com.fairuniversal.offlineotp.domain

/** Object-valued query result so throwing storage ports can be implemented through Objective-C.
 * Swift cannot witness an NSError-bearing protocol method returning a primitive Boolean.
 * Errors still throw; false is never substituted for an unsuccessful query.
 */
class PersistenceFlag(val value: Boolean)

/** An operation-scoped storage port. Reads return fresh, bounded caller-owned ciphertext buffers.
 * Writes must atomically replace, or throw; an exception MAY mean the replacement already happened.
 * The owner must serialize access to a vault/backup pair across a whole executor operation.
 */
interface PersistenceByteStore {
    @Throws(Exception::class) fun exists(): PersistenceFlag
    @Throws(Exception::class) fun hasPending(): PersistenceFlag = PersistenceFlag(false)
    @Throws(Exception::class) fun read(): ByteArray
    @Throws(Exception::class) fun writeAtomic(bytes: ByteArray)
}
/** One verified whole-snapshot settings publication after a self-contained promotion.
 * The platform capability must propagate errors, never discard them in nonthrowing setters. */
interface VaultSettingsPublication {
    @Throws(Exception::class) fun publish()
}
enum class PersistenceExecutionFailure { CANCELED, INVALID_INPUT, MISSING, CONFLICT, BACKUP_FAILED, IO_FAILURE, AUTHENTICATION_FAILED, RECOVERY_REQUIRED, ALREADY_EXISTS }
class PersistenceExecutionResult internal constructor(val failure: PersistenceExecutionFailure?) {
    val saved: Boolean get() = failure == null
    override fun toString() = "PersistenceExecutionResult(redacted)"
}

/** Executes verification, rollback preservation and promotion. No automatic rollback on ambiguous
 * acknowledgment: quarantine this instance and retain both files for explicit authenticated recovery.
 * Self-contained container headers permit restart recovery without publishing stale KDF settings.
 */
class VaultPersistenceExecutor(private val crypto: VaultCryptoEngine,
    private val admission: VaultMutationAdmission = VaultMutationAdmission()) {
    var recoveryRequired: Boolean
        get() = admission.blocked
        private set(value) { if (value) admission.quarantine() else admission.recovered() }
    /** Called only after verified promotion by the transaction caller. Publication failure is
     * uncertain: preserve both files and refuse further ordinary commits/backup operations. */
    private fun publishSettings(publication: VaultSettingsPublication): PersistenceExecutionResult {
        if (recoveryRequired) return failure(PersistenceExecutionFailure.RECOVERY_REQUIRED)
        return try { publication.publish(); success() }
        catch (_: Exception) { recoveryRequired = true; failure(PersistenceExecutionFailure.RECOVERY_REQUIRED) }
    }
    fun canInitialize(vault: PersistenceByteStore, backup: PersistenceByteStore): Boolean = try {
        !recoveryRequired && !vault.exists().value && !backup.exists().value && !vault.hasPending().value && !backup.hasPending().value
    } catch (_: Exception) { false }

    fun commit(vault: PersistenceByteStore, backup: PersistenceByteStore, candidate: ByteArray, key: ByteArray,
        document: String, expectedCurrent: ByteArray?, previousKey: ByteArray?, keepBackup: Boolean, initialize: Boolean,
        publication: VaultSettingsPublication? = null): PersistenceExecutionResult {
        return commitAdmitted(vault, backup, candidate, key, document, expectedCurrent, previousKey,
            keepBackup, initialize, publication) { true }
    }

    internal fun pendingFailure(vault: PersistenceByteStore, backup: PersistenceByteStore): PersistenceExecutionFailure? {
        if (recoveryRequired) return PersistenceExecutionFailure.RECOVERY_REQUIRED
        if (vault.hasPending().value || backup.hasPending().value) {
            recoveryRequired = true
            return PersistenceExecutionFailure.RECOVERY_REQUIRED
        }
        return null
    }

    /** Cancellation is checked before any backup and after verified backup, never during promotion.
     * Caller serialization is required; a permission predicate is not a filesystem lock. */
    internal fun commitAdmitted(vault: PersistenceByteStore, backup: PersistenceByteStore, candidate: ByteArray, key: ByteArray,
        document: String, expectedCurrent: ByteArray?, previousKey: ByteArray?, keepBackup: Boolean, initialize: Boolean,
        publication: VaultSettingsPublication?, permitted: () -> Boolean): PersistenceExecutionResult {
        return commitWithKeys(vault, backup, candidate, decryption(key), document, expectedCurrent,
            previousKey?.let { decryption(it) }, keepBackup, initialize, publication, permitted)
    }

    private fun commitWithKeys(vault: PersistenceByteStore, backup: PersistenceByteStore, candidate: ByteArray, key: VaultKeyDecryption,
        document: String, expectedCurrent: ByteArray?, previousKey: VaultKeyDecryption?, keepBackup: Boolean, initialize: Boolean,
        publication: VaultSettingsPublication?, permitted: () -> Boolean): PersistenceExecutionResult {
        if (recoveryRequired) return failure(PersistenceExecutionFailure.RECOVERY_REQUIRED)
        if (candidate.size !in 29..MAX_BYTES || (initialize && (keepBackup || expectedCurrent != null))) return failure(PersistenceExecutionFailure.INVALID_INPUT)
        if (EntryModelCodec().decode(document).models == null) return failure(PersistenceExecutionFailure.INVALID_INPUT)
        var current: ByteArray? = null
        try {
            if (vault.hasPending().value || backup.hasPending().value) { recoveryRequired = true; return failure(PersistenceExecutionFailure.RECOVERY_REQUIRED) }
            // Verify the exact proposed document, not merely an authentic but different ciphertext.
            authenticate(candidate, key, document)
            if (initialize) {
                if (!canInitialize(vault, backup)) return failure(PersistenceExecutionFailure.ALREADY_EXISTS)
            } else {
                if (!vault.exists().value) return failure(PersistenceExecutionFailure.MISSING)
                current = read(vault)
                if (expectedCurrent == null || !current.contentEquals(expectedCurrent)) return failure(PersistenceExecutionFailure.CONFLICT)
                authenticate(current, previousKey ?: key, null)
            }
            if (!permitted()) return failure(PersistenceExecutionFailure.CANCELED)
            if (keepBackup) {
                val prior = current ?: return failure(PersistenceExecutionFailure.MISSING)
                try { writeChecked(backup, prior) }
                catch (_: Exception) { recoveryRequired = true; return failure(PersistenceExecutionFailure.BACKUP_FAILED) }
            }
            if (!permitted()) return failure(PersistenceExecutionFailure.CANCELED)
            pendingFailure(vault, backup)?.let { return failure(it) }
            if (initialize) {
                if (vault.exists().value || backup.exists().value || vault.hasPending().value || backup.hasPending().value) return failure(PersistenceExecutionFailure.CONFLICT)
            } else {
                val latest = read(vault)
                try { if (!latest.contentEquals(current)) return failure(PersistenceExecutionFailure.CONFLICT) }
                finally { latest.fill(0) }
            }
            val promoted = promote(vault, candidate)
            return if (promoted.saved && publication != null) publishSettings(publication) else promoted
        } catch (_: AuthenticationFailure) { return failure(PersistenceExecutionFailure.AUTHENTICATION_FAILED) }
        catch (_: Exception) { return failure(PersistenceExecutionFailure.IO_FAILURE) }
        finally { current?.fill(0) }
    }
    fun backup(vault: PersistenceByteStore, backup: PersistenceByteStore, key: ByteArray): PersistenceExecutionResult {
        if (recoveryRequired) return failure(PersistenceExecutionFailure.RECOVERY_REQUIRED)
        var bytes: ByteArray? = null
        return try {
            if (vault.hasPending().value || backup.hasPending().value) { recoveryRequired = true; return failure(PersistenceExecutionFailure.RECOVERY_REQUIRED) }
            bytes = read(vault); authenticate(bytes, key, null)
            try { writeChecked(backup, bytes); success() }
            catch (_: Exception) { recoveryRequired = true; failure(PersistenceExecutionFailure.BACKUP_FAILED) }
        } catch (_: AuthenticationFailure) { failure(PersistenceExecutionFailure.AUTHENTICATION_FAILED) }
        catch (_: Exception) { failure(PersistenceExecutionFailure.IO_FAILURE) }
        finally { bytes?.fill(0) }
    }
    /** Explicit recovery only. Never changes/deletes the rollback file, including on failure.
     * A valid backup key is mandatory; unauthenticated bytes cannot authorize a promotion.
     */
    fun restore(vault: PersistenceByteStore, backup: PersistenceByteStore, key: ByteArray): PersistenceExecutionResult {
        var bytes: ByteArray? = null
        return try {
            if (vault.hasPending().value || backup.hasPending().value) { recoveryRequired = true; return failure(PersistenceExecutionFailure.RECOVERY_REQUIRED) }
            bytes = read(backup); authenticate(bytes, key, null)
            promote(vault, bytes).also { if (it.saved) recoveryRequired = false }
        } catch (_: AuthenticationFailure) { failure(PersistenceExecutionFailure.AUTHENTICATION_FAILED) }
        catch (_: Exception) { failure(PersistenceExecutionFailure.IO_FAILURE) }
        finally { bytes?.fill(0) }
    }
    private fun promote(vault: PersistenceByteStore, bytes: ByteArray): PersistenceExecutionResult = try {
        writeChecked(vault, bytes); success()
    } catch (_: Exception) { recoveryRequired = true; failure(PersistenceExecutionFailure.RECOVERY_REQUIRED) }
    private fun read(store: PersistenceByteStore): ByteArray {
        val bytes = store.read()
        if (bytes.size !in 29..MAX_BYTES) { bytes.fill(0); throw IllegalArgumentException() }
        return bytes
    }
    private fun writeChecked(store: PersistenceByteStore, bytes: ByteArray) {
        store.writeAtomic(bytes)
        val readback = read(store)
        try { check(readback.contentEquals(bytes)) } finally { readback.fill(0) }
    }
    private fun decryption(key: ByteArray) = object : VaultKeyDecryption {
        override fun portableKeySize() = key.size
        override fun open(nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray {
            val sealed = nonce + ciphertext
            return try { crypto.open(sealed, key, aad) } finally { sealed.fill(0) }
        }
    }
    private fun authenticate(bytes: ByteArray, key: ByteArray, document: String?) = authenticate(bytes, decryption(key), document)
    private fun authenticate(bytes: ByteArray, key: VaultKeyDecryption, document: String?) {
        var plaintext: ByteArray? = null
        try {
            plaintext = VaultOpenExecutor().decryptWithKey(bytes, key)
            val text = plaintext.decodeToString(throwOnInvalidSequence = true)
            if (document != null && text != document) throw AuthenticationFailure()
            if (EntryModelCodec().decode(text).models == null) throw AuthenticationFailure()
        } catch (_: Exception) { throw AuthenticationFailure() }
        finally { plaintext?.fill(0) }
    }

    /** Normal save preserves the current format and never needs exportable key material. */
    fun saveWithKey(document: String, key: VaultKeyEncryption, vault: PersistenceByteStore,
        backup: PersistenceByteStore): PersistenceExecutionResult {
        if (recoveryRequired) return failure(PersistenceExecutionFailure.RECOVERY_REQUIRED)
        if (EntryModelCodec().decode(document).models == null) return failure(PersistenceExecutionFailure.INVALID_INPUT)
        var prior: ByteArray? = null
        var plain: ByteArray? = null
        var header: ByteArray? = null
        var nonce: ByteArray? = null
        var ciphertext: ByteArray? = null
        var candidate: ByteArray? = null
        try {
            pendingFailure(vault, backup)?.let { return failure(it) }
            if (!vault.exists().value) return failure(PersistenceExecutionFailure.MISSING)
            prior = read(vault)
            authenticate(prior, key, null)
            val protocol = VaultProtocol()
            header = if (protocol.isVault(prior)) protocol.vaultHeader(prior, prior.size).header?.bytes()
                ?: return failure(PersistenceExecutionFailure.INVALID_INPUT) else byteArrayOf()
            plain = document.encodeToByteArray(throwOnInvalidSequence = true)
            if (plain.size > VaultProtocol.MAX_PLAINTEXT_BYTES) return failure(PersistenceExecutionFailure.INVALID_INPUT)
            val sealed = key.seal(plain, header)
            try { nonce = sealed.nonceBytes(); ciphertext = sealed.ciphertextBytes() } finally { sealed.destroy() }
            if (nonce.size != 12 || ciphertext.size != plain.size + 16) return failure(PersistenceExecutionFailure.INVALID_INPUT)
            candidate = header + nonce + ciphertext
            return commitWithKeys(vault, backup, candidate, key, document, prior, null, false, false, null) { true }
        } catch (_: AuthenticationFailure) { return failure(PersistenceExecutionFailure.AUTHENTICATION_FAILED) }
        catch (_: IllegalArgumentException) { return failure(PersistenceExecutionFailure.INVALID_INPUT) }
        catch (_: Exception) { return failure(PersistenceExecutionFailure.IO_FAILURE) }
        finally { prior?.fill(0); plain?.fill(0); header?.fill(0); nonce?.fill(0); ciphertext?.fill(0); candidate?.fill(0) }
    }
    /** Metadata-backed Android create/rekey. Caller holds the whole-operation lock.
     * Existing documents are authenticated and retained exactly, without native model round trips. */
    fun changeKeyWithJournal(initialize: Boolean, initialDocument: String?, oldKey: VaultKeyDecryption?,
        newKey: VaultKeyEncryption?, descriptor: ByteArray?, vault: PersistenceByteStore,
        backup: PersistenceByteStore, transactions: JournalTransactionExecutor,
        journal: JournalTransactionPort, transactionId: String): JournalKeyChangeResult {
        if (recoveryRequired || transactions.blocked) return JournalKeyChangeResult(PersistenceExecutionFailure.RECOVERY_REQUIRED)
        if (newKey == null) return JournalKeyChangeResult(PersistenceExecutionFailure.INVALID_INPUT)
        var prior: ByteArray? = null
        var plain: ByteArray? = null
        var candidate: ByteArray? = null
        var nonce: ByteArray? = null
        var ciphertext: ByteArray? = null
        val header = descriptor?.copyOf() ?: byteArrayOf()
        try {
            pendingFailure(vault, backup)?.let { return JournalKeyChangeResult(it) }
            val document: String
            if (initialize) {
                if (!canInitialize(vault, backup)) return JournalKeyChangeResult(PersistenceExecutionFailure.ALREADY_EXISTS)
                document = initialDocument ?: "[]"
            } else {
                if (!vault.exists().value) return JournalKeyChangeResult(PersistenceExecutionFailure.MISSING)
                if (oldKey == null) return JournalKeyChangeResult(PersistenceExecutionFailure.AUTHENTICATION_FAILED,
                    readFailure = PersistenceReadFailure.MISSING_KEY)
                prior = read(vault)
                val snapshot = checkNotNull(prior)
                val opened = VaultOpenExecutor().openWithKey(object : PersistenceByteStore {
                    override fun exists() = PersistenceFlag(true)
                    override fun read() = snapshot.copyOf()
                    override fun writeAtomic(bytes: ByteArray) = error("Read-only snapshot")
                }, oldKey)
                opened.failure?.let {
                    return JournalKeyChangeResult(PersistenceExecutionFailure.AUTHENTICATION_FAILED, readFailure = it)
                }
                document = checkNotNull(opened.document)
                if (VaultProtocol().isVault(prior) && descriptor == null)
                    return JournalKeyChangeResult(PersistenceExecutionFailure.INVALID_INPUT)
            }
            val parsed = EntryDocumentCodec().decode(document).document
                ?: return JournalKeyChangeResult(PersistenceExecutionFailure.INVALID_INPUT)
            parsed.destroy()
            if (descriptor != null) {
                val metadata = VaultProtocol().vaultDescriptor(header).header
                    ?: return JournalKeyChangeResult(PersistenceExecutionFailure.INVALID_INPUT)
                if (newKey.portableKeySize() != metadata.keyBytes)
                    return JournalKeyChangeResult(PersistenceExecutionFailure.INVALID_INPUT)
            }
            plain = document.encodeToByteArray(throwOnInvalidSequence = true)
            if (plain.size > VaultProtocol.MAX_PLAINTEXT_BYTES)
                return JournalKeyChangeResult(PersistenceExecutionFailure.INVALID_INPUT)
            val sealed = newKey.seal(plain, header)
            try { nonce = sealed.nonceBytes(); ciphertext = sealed.ciphertextBytes() }
            finally { sealed.destroy() }
            if (nonce.size != 12 || ciphertext.size != plain.size + 16)
                return JournalKeyChangeResult(PersistenceExecutionFailure.INVALID_INPUT)
            candidate = header + nonce + ciphertext
            authenticate(candidate, newKey, document)
            // Conflict and pending checks precede backup and settings side effects.
            pendingFailure(vault, backup)?.let { return JournalKeyChangeResult(it) }
            if (initialize) {
                if (!canInitialize(vault, backup)) return JournalKeyChangeResult(PersistenceExecutionFailure.ALREADY_EXISTS)
            } else {
                val actual = read(vault)
                try { if (!actual.contentEquals(prior)) return JournalKeyChangeResult(PersistenceExecutionFailure.CONFLICT) }
                finally { actual.fill(0) }
                try { writeChecked(backup, checkNotNull(prior)) }
                catch (_: Exception) {
                    recoveryRequired = true
                    return JournalKeyChangeResult(PersistenceExecutionFailure.BACKUP_FAILED)
                }
            }
            pendingFailure(vault, backup)?.let { return JournalKeyChangeResult(it) }
            if (!initialize) {
                val actual = read(vault)
                try { if (!actual.contentEquals(prior)) return JournalKeyChangeResult(PersistenceExecutionFailure.CONFLICT) }
                finally { actual.fill(0) }
            }
            // Backup/readback capabilities may expose interrupted staging after the first check.
            // Never publish settings while either store now reports an unresolved atomic write.
            pendingFailure(vault, backup)?.let { return JournalKeyChangeResult(it) }
            return when (transactions.publish(journal, transactionId, candidate)) {
                JournalTransactionResult.SAVED -> JournalKeyChangeResult(null)
                JournalTransactionResult.CANCELED -> JournalKeyChangeResult(PersistenceExecutionFailure.CANCELED)
                JournalTransactionResult.INVALID_INPUT -> JournalKeyChangeResult(PersistenceExecutionFailure.INVALID_INPUT)
                JournalTransactionResult.RECOVERY_UNKNOWN -> JournalKeyChangeResult(PersistenceExecutionFailure.RECOVERY_REQUIRED)
                JournalTransactionResult.RECOVERY_COMMITTED -> JournalKeyChangeResult(PersistenceExecutionFailure.RECOVERY_REQUIRED, true)
            }
        } catch (_: VaultOpenException) { return JournalKeyChangeResult(PersistenceExecutionFailure.AUTHENTICATION_FAILED) }
        catch (_: AuthenticationFailure) { return JournalKeyChangeResult(PersistenceExecutionFailure.AUTHENTICATION_FAILED) }
        catch (_: IllegalArgumentException) { return JournalKeyChangeResult(PersistenceExecutionFailure.INVALID_INPUT) }
        catch (_: Exception) { return JournalKeyChangeResult(PersistenceExecutionFailure.IO_FAILURE) }
        finally { prior?.fill(0); plain?.fill(0); candidate?.fill(0); nonce?.fill(0); ciphertext?.fill(0); header.fill(0) }
    }
    private fun success() = PersistenceExecutionResult(null)
    private fun failure(error: PersistenceExecutionFailure) = PersistenceExecutionResult(error)
    private class AuthenticationFailure : Exception()
    override fun toString() = "VaultPersistenceExecutor(redacted)"
    companion object { const val MAX_BYTES = PortableInputLimits.MAX_DOCUMENT_BYTES }
}

/** Distinguishes acknowledged metadata with unfinished vault promotion. Never carries secrets. */
class JournalKeyChangeResult internal constructor(val failure: PersistenceExecutionFailure?, val metadataCommitted: Boolean = false,
    val readFailure: PersistenceReadFailure? = null)
