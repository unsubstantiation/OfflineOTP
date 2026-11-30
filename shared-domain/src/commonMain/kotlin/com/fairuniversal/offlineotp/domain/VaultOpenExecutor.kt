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
    fun open(port: VaultOpenPort): VaultOpenResult {
        var encrypted: ByteArray? = null
        var plaintext: ByteArray? = null
        return try {
            if (!port.exists().value) return failed(PersistenceReadFailure.MISSING)
            encrypted = port.read()
            if (encrypted.size !in 28..VaultPersistenceExecutor.MAX_BYTES) return failed(PersistenceReadFailure.CORRUPT)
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
