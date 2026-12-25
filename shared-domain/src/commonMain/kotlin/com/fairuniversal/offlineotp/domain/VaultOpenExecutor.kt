package com.fairuniversal.offlineotp.domain

/** Operation-scoped capabilities. Reads/decryption return fresh owned buffers; borrowed inputs
 * must not be modified. The caller serializes the entire operation with vault/session mutation.
 * Native exception types are translated at the capability boundary, never inspected by common code.
 */
interface VaultOpenPort {
    @Throws(Exception::class) fun exists(): PersistenceFlag
    @Throws(Exception::class) fun read(): ByteArray
    @Throws(Exception::class) fun decrypt(ciphertext: ByteArray): ByteArray
}
/** Opaque key capability: common code never requests key material, only its size. */
interface VaultKeyDecryption {
    @Throws(Exception::class) fun portableKeySize(): Int
    @Throws(Exception::class) fun open(nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray
}

/** The provider chooses the nonce.
 * Arrays transfer to this destroyable result; framing and verification stay common-owned. */
class VaultKeySealResult(private val nonce: ByteArray, private val ciphertext: ByteArray) {
    fun nonceBytes(): ByteArray = nonce.copyOf()
    fun ciphertextBytes(): ByteArray = ciphertext.copyOf()
    fun destroy() { nonce.fill(0); ciphertext.fill(0) }
    override fun toString() = "VaultKeySealResult(redacted)"
}
interface VaultKeyEncryption : VaultKeyDecryption {
    @Throws(Exception::class) fun seal(plaintext: ByteArray, aad: ByteArray): VaultKeySealResult
}

class VaultOpenException(val failure: PersistenceReadFailure) : Exception("Vault open failed")
class VaultOpenResult internal constructor(val document: String?, val failure: PersistenceReadFailure?) {
    override fun toString() = "VaultOpenResult(redacted)"
}

/** One read/authenticate/validate owner for password and already-derived-key opening. No write,
 * fallback, session activation or partial document escapes on failure. Native model conversion and
 * key publication happen only after success. Temporary ciphertext and plaintext are always cleared;
 * returned immutable document strings cannot be physically wiped and must be released by callers.
 */
class VaultOpenExecutor {
    fun openWithKey(vault: PersistenceByteStore, key: VaultKeyDecryption?): VaultOpenResult = open(object : VaultOpenPort {
        override fun exists(): PersistenceFlag {
            val present = storage { vault.exists() }
            if (present.value && key == null) throw VaultOpenException(PersistenceReadFailure.MISSING_KEY)
            return present
        }
        override fun read(): ByteArray = storage { vault.read() }
        override fun decrypt(ciphertext: ByteArray): ByteArray = decryptWithKey(ciphertext, checkNotNull(key))
    })

    internal fun decryptWithKey(bytes: ByteArray, key: VaultKeyDecryption): ByteArray {
        val protocol = VaultProtocol()
        val header = protocol.vaultHeader(bytes, bytes.size).header
            ?: throw VaultOpenException(PersistenceReadFailure.CORRUPT)
        val offset = header.encryptedOffset
        val aad = header.bytes()
        val nonce = bytes.copyOfRange(offset, offset + 12)
        val ciphertext = bytes.copyOfRange(offset + 12, bytes.size)
        try {
            if (key.portableKeySize() != header.keyBytes)
                throw VaultOpenException(PersistenceReadFailure.AUTHENTICATION_FAILED)
            return key.open(nonce, ciphertext, aad)
        } catch (error: VaultOpenException) { throw error }
        catch (_: Exception) { throw VaultOpenException(PersistenceReadFailure.AUTHENTICATION_FAILED) }
        finally { aad.fill(0); nonce.fill(0); ciphertext.fill(0) }
    }
    private inline fun <T> storage(block: () -> T): T = try { block() }
        catch (_: Exception) { throw VaultOpenException(PersistenceReadFailure.IO_FAILURE) }

    fun open(port: VaultOpenPort): VaultOpenResult {
        var encrypted: ByteArray? = null
        var plaintext: ByteArray? = null
        return try {
            if (!port.exists().value) return failed(PersistenceReadFailure.MISSING)
            encrypted = port.read()
            if (encrypted.size !in VaultProtocol.OVERHEAD_BYTES + 1..VaultPersistenceExecutor.MAX_BYTES) return failed(PersistenceReadFailure.CORRUPT)
            plaintext = port.decrypt(encrypted)
            if (plaintext.size > VaultCryptoEngine.MAX_BYTES) return failed(PersistenceReadFailure.CORRUPT)
            val document = plaintext.decodeToString(throwOnInvalidSequence = true)
            val parsed = EntryDocumentCodec().decode(document).document ?: return failed(PersistenceReadFailure.CORRUPT)
            parsed.destroy()
            VaultOpenResult(document, null)
        } catch (error: VaultOpenException) { failed(error.failure) }
        catch (_: Exception) { failed(PersistenceReadFailure.CORRUPT) }
        finally { plaintext?.fill(0); encrypted?.fill(0) }
    }
    private fun failed(failure: PersistenceReadFailure) = VaultOpenResult(null, failure)
    override fun toString() = "VaultOpenExecutor(redacted)"
}
