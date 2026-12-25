package com.fairuniversal.offlineotp.domain

class VaultPasswordOperationResult internal constructor(
    val failure: PersistenceExecutionFailure?, val readFailure: PersistenceReadFailure?,
    val document: String?, private var key: ByteArray?
) {
    fun keyBytes(): ByteArray? = key?.copyOf()
    fun destroy() { key?.fill(0); key = null }
    override fun toString() = "VaultPasswordOperationResult(redacted)"
}

class VaultSnapshotResult internal constructor(private var output: ByteArray?, val failure: PersistenceReadFailure?) {
    fun bytes(): ByteArray? = output?.copyOf()
    fun destroy() { output?.fill(0); output = null }
    override fun toString() = "VaultSnapshotResult(redacted)"
}

/** Whole credential-changing operations. Caller serializes the store pair for the entire call.
 * The same persistence executor must serve saves/recovery, so publication quarantine is not lost.
 * Native code supplies files only; it cannot sequence prepare/promotion/publication.
 */
class VaultPasswordOperations(private val crypto: VaultCryptoEngine,
    passwords: VaultPasswordCredentials, private val persistence: VaultPersistenceExecutor) {
    private val provisioning = VaultPasswordProvisioning(passwords, crypto::random)
    private val opener = VaultPasswordOpen(passwords, crypto)

    fun openPassword(password: String, vault: PersistenceByteStore): VaultPasswordOperationResult {
        var key: ByteArray? = null
        try {
            val opened = VaultOpenExecutor().open(object : VaultOpenPort {
                override fun exists(): PersistenceFlag {
                    val present = storage { vault.exists() }
                    if (present.value && password.isEmpty()) throw VaultOpenException(PersistenceReadFailure.AUTHENTICATION_FAILED)
                    return present
                }
                override fun read(): ByteArray = storage { vault.read() }
                override fun decrypt(ciphertext: ByteArray): ByteArray {
                    val authenticated = opener.open(password, ciphertext)
                    return try {
                        authenticated.failure?.let { throw VaultOpenException(it) }
                        key = authenticated.keyBytes() ?: throw VaultOpenException(PersistenceReadFailure.CORRUPT)
                        authenticated.plaintextBytes() ?: throw VaultOpenException(PersistenceReadFailure.CORRUPT)
                    } finally { authenticated.destroy() }
                }
            })
            opened.failure?.let { return readFailed(it) }
            val transferred = key; key = null
            return VaultPasswordOperationResult(null, null, opened.document, transferred)
        } finally { key?.fill(0) }
    }

    fun openWithKey(key: ByteArray, vault: PersistenceByteStore): VaultOpenResult = VaultOpenExecutor().open(object : VaultOpenPort {
        override fun exists(): PersistenceFlag = storage { vault.exists() }
        override fun read(): ByteArray = storage { vault.read() }
        override fun decrypt(ciphertext: ByteArray): ByteArray = decryptBytes(ciphertext, key)
    })

    fun snapshot(key: ByteArray, vault: PersistenceByteStore): VaultSnapshotResult {
        var failure = PersistenceReadFailure.CORRUPT
        return try {
            val bytes = VaultSnapshotExecutor().snapshot(object : VaultSnapshotPort {
                override fun read(): ByteArray = try { vault.read() }
                    catch (_: Exception) { failure = PersistenceReadFailure.IO_FAILURE; throw VaultOpenException(failure) }
                override fun authenticate(ciphertext: ByteArray): ByteArray = try { decryptBytes(ciphertext, key) }
                    catch (error: VaultOpenException) { failure = error.failure; throw error }
            })
            VaultSnapshotResult(bytes, null)
        } catch (_: Exception) { VaultSnapshotResult(null, failure) }
    }

    private fun decryptBytes(bytes: ByteArray, key: ByteArray): ByteArray = VaultOpenExecutor().decryptWithKey(bytes,
        object : VaultKeyDecryption {
            override fun portableKeySize() = key.size
            override fun open(nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray {
                val sealed = nonce + ciphertext
                return try { crypto.open(sealed, key, aad) } finally { sealed.fill(0) }
            }
        })
    private inline fun <T> storage(block: () -> T): T = try { block() }
        catch (_: Exception) { throw VaultOpenException(PersistenceReadFailure.IO_FAILURE) }

    fun create(password: String, document: String, vault: PersistenceByteStore, backup: PersistenceByteStore,
        publication: VaultSettingsPublication? = null): VaultPasswordOperationResult {
        if (persistence.recoveryRequired) return failed(PersistenceExecutionFailure.RECOVERY_REQUIRED)
        if (!persistence.canInitialize(vault, backup)) return failed(PersistenceExecutionFailure.ALREADY_EXISTS)
        if (!validPassword(password) || EntryModelCodec().decode(document).models == null)
            return failed(PersistenceExecutionFailure.INVALID_INPUT)
        return write(password, document, vault, backup, null, null, publication)
    }

    fun rekey(currentPassword: String, newPassword: String, vault: PersistenceByteStore, backup: PersistenceByteStore,
        publication: VaultSettingsPublication? = null): VaultPasswordOperationResult {
        if (persistence.recoveryRequired) return failed(PersistenceExecutionFailure.RECOVERY_REQUIRED)
        if (!validPassword(newPassword)) return failed(PersistenceExecutionFailure.INVALID_INPUT)
        var prior: ByteArray? = null
        var oldKey: ByteArray? = null
        var plain: ByteArray? = null
        try {
            if (!vault.exists().value) return readFailed(PersistenceReadFailure.MISSING)
            prior = vault.read()
            val opened = opener.open(currentPassword, prior)
            try {
                opened.failure?.let { return readFailed(it) }
                oldKey = opened.keyBytes() ?: return readFailed(PersistenceReadFailure.CORRUPT)
                plain = opened.plaintextBytes() ?: return readFailed(PersistenceReadFailure.CORRUPT)
            } finally { opened.destroy() }
            val document = try { plain.decodeToString(throwOnInvalidSequence = true) }
                catch (_: Exception) { return readFailed(PersistenceReadFailure.CORRUPT) }
            if (EntryModelCodec().decode(document).models == null) return readFailed(PersistenceReadFailure.CORRUPT)
            return write(newPassword, document, vault, backup, prior, oldKey, publication)
        } catch (_: Exception) { return readFailed(PersistenceReadFailure.IO_FAILURE) }
        finally { prior?.fill(0); oldKey?.fill(0); plain?.fill(0) }
    }

    /** Normal save keeps the container header, so the password and its parameters are unchanged. */
    fun save(document: String, key: ByteArray, vault: PersistenceByteStore, backup: PersistenceByteStore): PersistenceExecutionResult {
        return persistence.saveWithKey(document, object : VaultKeyEncryption {
            override fun portableKeySize() = key.size
            override fun open(nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray {
                val sealed = nonce + ciphertext
                return try { crypto.open(sealed, key, aad) } finally { sealed.fill(0) }
            }
            override fun seal(plaintext: ByteArray, aad: ByteArray): VaultKeySealResult {
                val nonce = crypto.random(12)
                val sealed = try { crypto.seal(plaintext, key, nonce, aad) }
                    catch (error: Exception) { nonce.fill(0); throw error }
                return try { VaultKeySealResult(nonce, sealed.copyOfRange(12, sealed.size)) }
                    finally { sealed.fill(0) }
            }
        }, vault, backup)
    }

    private fun write(password: String, document: String, vault: PersistenceByteStore, backup: PersistenceByteStore,
        prior: ByteArray?, oldKey: ByteArray?, publication: VaultSettingsPublication?): VaultPasswordOperationResult {
        var provision: VaultPasswordProvision? = null
        var key: ByteArray? = null
        var plain: ByteArray? = null
        var candidate: ByteArray? = null
        try {
            plain = document.encodeToByteArray(throwOnInvalidSequence = true)
            if (plain.size > VaultProtocol.MAX_PLAINTEXT_BYTES) return failed(PersistenceExecutionFailure.INVALID_INPUT)
            val staged = provisioning.provision(password); provision = staged
            key = staged.keyBytes()
            val header = staged.headerBytes()
            val sealed = VaultContainerCrypto(crypto).seal(plain, key, header)
            try { candidate = sealed.bytes() ?: return failed(PersistenceExecutionFailure.IO_FAILURE) }
            finally { sealed.destroy(); header.fill(0) }
            val result = persistence.commit(vault, backup, candidate, key, document, prior, oldKey,
                keepBackup = prior != null, initialize = prior == null, publication = publication)
            if (!result.saved) return failed(if (persistence.recoveryRequired) PersistenceExecutionFailure.RECOVERY_REQUIRED else checkNotNull(result.failure))
            val transferred = if (prior != null) key else null
            if (prior != null) key = null
            return VaultPasswordOperationResult(null, null, if (prior != null) document else null, transferred)
        } catch (_: IllegalArgumentException) { return failed(PersistenceExecutionFailure.INVALID_INPUT) }
        catch (_: Exception) { return failed(PersistenceExecutionFailure.IO_FAILURE) }
        finally { provision?.destroy(); key?.fill(0); plain?.fill(0); candidate?.fill(0) }
    }
    private fun validPassword(value: String): Boolean = value.length in 1..1024 &&
        try { value.encodeToByteArray(throwOnInvalidSequence = true).fill(0); true } catch (_: Exception) { false }
    private fun failed(value: PersistenceExecutionFailure) = VaultPasswordOperationResult(value, null, null, null)
    private fun readFailed(value: PersistenceReadFailure) = VaultPasswordOperationResult(null, value, null, null)
}
