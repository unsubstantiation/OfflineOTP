package com.fairuniversal.offlineotp.domain

/** Read legacy sidecars only after the common owner selects a legacy file. */
interface VaultCredentialSettingsSource {
    @Throws(Exception::class) fun strings(): Map<String, String>
    @Throws(Exception::class) fun integers(): Map<String, Long>
}

interface VaultCredentialPublication {
    @Throws(Exception::class)
    fun publish(strings: Map<String, String>, integers: Map<String, Int>)
}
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
 * Native code supplies files/settings only; it cannot sequence prepare/promotion/publication.
 */
class VaultPasswordOperations(private val crypto: VaultCryptoEngine,
    passwords: VaultPasswordCredentials, private val persistence: VaultPersistenceExecutor) {
    private val provisioning = VaultPasswordProvisioning(passwords, crypto::random)
    private val opener = VaultPasswordOpen(passwords, crypto)
    private val protocol = VaultProtocol()

    fun openPassword(password: String, vault: PersistenceByteStore, strings: Map<String, String>,
        integers: Map<String, Long>): VaultPasswordOperationResult {
        return openPasswordFromSettings(password, vault, object : VaultCredentialSettingsSource {
            override fun strings() = strings
            override fun integers() = integers
        })
    }

    fun openPasswordFromSettings(password: String, vault: PersistenceByteStore,
        settings: VaultCredentialSettingsSource): VaultPasswordOperationResult {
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
                    val parameters = mutableMapOf<String, Int>()
                    val container = protocol.isVault(ciphertext)
                    val strings = if (container) emptyMap() else storage { settings.strings() }
                    val integers = if (container) emptyMap() else storage { settings.integers() }
                    for ((name, value) in integers) {
                        if (value !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) throw VaultOpenException(PersistenceReadFailure.CORRUPT)
                        parameters[name] = value.toInt()
                    }
                    val authenticated = opener.open(password, ciphertext, strings, parameters)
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
        publication: VaultCredentialPublication): VaultPasswordOperationResult {
        if (persistence.recoveryRequired) return failed(PersistenceExecutionFailure.RECOVERY_REQUIRED)
        if (!persistence.canInitialize(vault, backup)) return failed(PersistenceExecutionFailure.ALREADY_EXISTS)
        if (!validPassword(password) || EntryModelCodec().decode(document).models == null)
            return failed(PersistenceExecutionFailure.INVALID_INPUT)
        return write(password, document, vault, backup, null, null, publication)
    }

    fun rekey(currentPassword: String, newPassword: String, vault: PersistenceByteStore, backup: PersistenceByteStore,
        strings: Map<String, String>, integers: Map<String, Long>, publication: VaultCredentialPublication): VaultPasswordOperationResult {
        return rekeyFromSettings(currentPassword, newPassword, vault, backup, object : VaultCredentialSettingsSource {
            override fun strings() = strings
            override fun integers() = integers
        }, publication)
    }

    fun rekeyFromSettings(currentPassword: String, newPassword: String, vault: PersistenceByteStore, backup: PersistenceByteStore,
        settings: VaultCredentialSettingsSource, publication: VaultCredentialPublication): VaultPasswordOperationResult {
        if (persistence.recoveryRequired) return failed(PersistenceExecutionFailure.RECOVERY_REQUIRED)
        if (!validPassword(newPassword)) return failed(PersistenceExecutionFailure.INVALID_INPUT)
        var prior: ByteArray? = null
        var oldKey: ByteArray? = null
        var plain: ByteArray? = null
        try {
            if (!vault.exists().value) return readFailed(PersistenceReadFailure.MISSING)
            prior = vault.read()
            if (prior.size !in 28..VaultPersistenceExecutor.MAX_BYTES) return readFailed(PersistenceReadFailure.CORRUPT)
            val parameters = mutableMapOf<String, Int>()
            val container = protocol.isVault(prior)
            val strings = if (container) emptyMap() else settings.strings()
            val integers = if (container) emptyMap() else settings.integers()
            for ((key, value) in integers) {
                if (value !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) return readFailed(PersistenceReadFailure.CORRUPT)
                parameters[key] = value.toInt()
            }
            val opened = opener.open(currentPassword, prior, strings, parameters)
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

    /** Explicit conversion only. Preserve the exact authenticated source as rollback; no settings publication.
     * Uses the same verified executor/quarantine as save and rekey, not the JVM phase-port promoter. */
    fun convertToContainer(password: String, vault: PersistenceByteStore, backup: PersistenceByteStore,
        strings: Map<String, String>, integers: Map<String, Long>): VaultPasswordOperationResult {
        return convertToContainerAdmitted(password, vault, backup, object : VaultCredentialSettingsSource {
            override fun strings() = strings
            override fun integers() = integers
        }) { true }
    }

    /** Whole explicit conversion, including cancellation, with deferred legacy sidecar access. */
    fun convertToContainerAdmitted(password: String, vault: PersistenceByteStore, backup: PersistenceByteStore,
        settings: VaultCredentialSettingsSource, permitted: () -> Boolean): VaultPasswordOperationResult {
        return convertWithSessionKey(password, vault, backup, settings, null, true, permitted)
    }

    /** Explicit password-mode conversion with optional opaque session-key corroboration. */
    fun convertWithSessionKey(password: String, vault: PersistenceByteStore, backup: PersistenceByteStore,
        settings: VaultCredentialSettingsSource, sessionKey: VaultKeyDecryption?, passwordMode: Boolean,
        permitted: () -> Boolean): VaultPasswordOperationResult {
        if (persistence.recoveryRequired) return failed(PersistenceExecutionFailure.RECOVERY_REQUIRED)
        if (!passwordMode || !validPassword(password)) return failed(PersistenceExecutionFailure.INVALID_INPUT)
        var source: ByteArray? = null
        var key: ByteArray? = null
        var plain: ByteArray? = null
        var candidate: ByteArray? = null
        var header: ByteArray? = null
        try {
            persistence.pendingFailure(vault, backup)?.let { return failed(it) }
            if (!permitted()) return failed(PersistenceExecutionFailure.CANCELED)
            if (!vault.exists().value) return readFailed(PersistenceReadFailure.MISSING)
            source = vault.read()
            if (source.size !in 29..VaultPersistenceExecutor.MAX_BYTES) return readFailed(PersistenceReadFailure.CORRUPT)
            val parameters = mutableMapOf<String, Int>()
            val container = protocol.isVault(source)
            val strings = if (container) emptyMap() else settings.strings()
            val integers = if (container) emptyMap() else settings.integers()
            for ((name, value) in integers) {
                if (value !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) return readFailed(PersistenceReadFailure.CORRUPT)
                parameters[name] = value.toInt()
            }
            val opened = opener.open(password, source, strings, parameters)
            try {
                opened.failure?.let { return readFailed(it) }
                key = opened.keyBytes() ?: return readFailed(PersistenceReadFailure.CORRUPT)
                plain = opened.plaintextBytes() ?: return readFailed(PersistenceReadFailure.CORRUPT)
            } finally { opened.destroy() }
            val document = try { plain.decodeToString(throwOnInvalidSequence = true) }
                catch (_: Exception) { return readFailed(PersistenceReadFailure.CORRUPT) }
            if (EntryModelCodec().decode(document).models == null) return readFailed(PersistenceReadFailure.CORRUPT)
            if (sessionKey != null) {
                val corroborated = try { VaultOpenExecutor().decryptWithKey(source, sessionKey) }
                    catch (_: Exception) { return readFailed(PersistenceReadFailure.AUTHENTICATION_FAILED) }
                try {
                    if (!corroborated.contentEquals(plain)) return readFailed(PersistenceReadFailure.AUTHENTICATION_FAILED)
                } finally { corroborated.fill(0) }
            }
            // An already portable file is still authenticated/validated, never silently accepted.
            if (container) return VaultPasswordOperationResult(null, null, null, null)
            header = VaultPasswordSettings().descriptor(strings, parameters)
            val sealed = VaultContainerCrypto(crypto).seal(plain, key, header)
            try { candidate = sealed.bytes() ?: return failed(PersistenceExecutionFailure.INVALID_INPUT) }
            finally { sealed.destroy() }
            val result = persistence.commitAdmitted(vault, backup, candidate, key, document, source, key,
                keepBackup = true, initialize = false, publication = null, permitted = permitted)
            return VaultPasswordOperationResult(result.failure, null, null, null)
        } catch (_: IllegalArgumentException) { return failed(PersistenceExecutionFailure.INVALID_INPUT) }
        catch (_: Exception) { return readFailed(PersistenceReadFailure.IO_FAILURE) }
        finally { source?.fill(0); key?.fill(0); plain?.fill(0); candidate?.fill(0); header?.fill(0) }
    }

    /** Normal save preserves the current wire format. Explicit conversion is a separate operation. */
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
        prior: ByteArray?, oldKey: ByteArray?, publication: VaultCredentialPublication): VaultPasswordOperationResult {
        var provision: VaultPasswordProvision? = null
        var key: ByteArray? = null
        var plain: ByteArray? = null
        var candidate: ByteArray? = null
        try {
            plain = document.encodeToByteArray(throwOnInvalidSequence = true)
            if (plain.size > VaultProtocol.MAX_PLAINTEXT_BYTES) return failed(PersistenceExecutionFailure.INVALID_INPUT)
            val staged = provisioning.provision(password); provision = staged
            key = staged.keyBytes()
            val header = VaultPasswordSettings().descriptor(staged.strings, staged.integers)
            val sealed = VaultContainerCrypto(crypto).seal(plain, key, header)
            try { candidate = sealed.bytes() ?: return failed(PersistenceExecutionFailure.IO_FAILURE) }
            finally { sealed.destroy(); header.fill(0) }
            val result = persistence.commit(vault, backup, candidate, key, document, prior, oldKey,
                keepBackup = prior != null, initialize = prior == null,
                publication = object : VaultSettingsPublication {
                    override fun publish() = publication.publish(staged.strings, staged.integers)
                })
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
