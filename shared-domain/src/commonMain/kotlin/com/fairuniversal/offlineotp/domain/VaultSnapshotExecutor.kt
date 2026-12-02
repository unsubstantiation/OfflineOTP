package com.fairuniversal.offlineotp.domain

/** Operation-scoped capabilities. Reads/plaintext return fresh owned buffers. The caller holds
 * the same vault/session lease as saves; exporting a snapshot never grants session authority. */
interface VaultSnapshotPort {
    @Throws(Exception::class) fun read(): ByteArray
    @Throws(Exception::class) fun authenticate(ciphertext: ByteArray): ByteArray
}

/** Full-copy export must be self-contained, authentic and a complete valid document. Never
 * derives credentials from settings, converts formats, re-encrypts or exposes failed ciphertext.
 * Success transfers the original byte buffer to the caller, who must clear it after use.
 */
class VaultSnapshotExecutor {
    /** Opaque provider key; common framing, full-document validation and buffer ownership apply. */
    @Throws(Exception::class)
    fun snapshotWithKey(vault: PersistenceByteStore, key: VaultKeyDecryption): ByteArray =
        snapshot(object : VaultSnapshotPort {
            override fun read() = vault.read()
            override fun authenticate(ciphertext: ByteArray) = VaultOpenExecutor().decryptWithKey(ciphertext, key)
        })

    @Throws(Exception::class)
    fun snapshot(port: VaultSnapshotPort): ByteArray {
        var source: ByteArray? = null
        var plaintext: ByteArray? = null
        var transferred = false
        try {
            val bytes = port.read()
            source = bytes
            require(bytes.size <= VaultPersistenceExecutor.MAX_BYTES)
            require(VaultProtocol().vaultHeader(bytes, bytes.size).header != null)
            plaintext = port.authenticate(bytes)
            require(plaintext.size <= VaultCryptoEngine.MAX_BYTES)
            val document = plaintext.decodeToString(throwOnInvalidSequence = true)
            val parsed = checkNotNull(EntryDocumentCodec().decode(document).document)
            parsed.destroy()
            transferred = true
            return bytes
        } catch (_: Exception) { throw IllegalStateException("Vault snapshot unavailable") }
        finally {
            plaintext?.fill(0)
            if (!transferred) source?.fill(0)
        }
    }
    override fun toString() = "VaultSnapshotExecutor(redacted)"
}
