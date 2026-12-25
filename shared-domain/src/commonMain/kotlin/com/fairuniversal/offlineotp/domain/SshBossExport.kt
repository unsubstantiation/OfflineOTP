package com.fairuniversal.offlineotp.domain

class SshBossBinaryReply(val bytes: ByteArray?, val error: String?) {
    fun destroy() { bytes?.fill(0) }
    override fun toString() = "SshBossBinaryReply(redacted)"
}
/** Platform primitives for the export. Returned buffers belong to the caller. */
interface SshBossExportCrypto {
    /** Argon2id v1.3: 64 MiB, 3 passes, 1 lane, 32 bytes. */
    fun derive(password: String, salt: ByteArray): ByteArray
    fun seal(key: ByteArray, nonce: ByteArray, plaintext: ByteArray, aad: ByteArray): ByteArray
}

/**
 * Writes the credential file SSHBoss imports (`Options → Credential vault → Import`):
 * `"SSHBVLT2" ‖ 16-byte salt ‖ 12-byte nonce ‖ AES-256-GCM ciphertext and tag`, with the marker as
 * associated data. Backups that SSHBoss writes are a different format, read by [SshBossBackupReader].
 */
class SshBossExport(private val crypto: SshBossExportCrypto) {
    fun exportFile(document: String, password: String?, salt: ByteArray?, nonce: ByteArray?): SshBossBinaryReply {
        var plain: ByteArray? = null; var key: ByteArray? = null
        return try {
            plain = SshBossInterchangeCodec().exportPlain(document) ?: throw SshBossFailure("INVALID_FORMAT")
            if (password == null) {
                val output = plain; plain = null
                SshBossBinaryReply(output, null)
            } else {
                if (password.isEmpty() || password.length > 1024) throw SshBossFailure("INVALID_PASSWORD")
                require(salt != null && salt.size == SALT_BYTES && nonce != null && nonce.size == NONCE_BYTES)
                // Refuse oversized ciphertext before expensive KDF work.
                require(plain.size <= EntryDocumentCodec.MAX_BYTES - 52)
                key = crypto.derive(password, salt); require(key.size == 32)
                val cipher = crypto.seal(key, nonce, plain, MAGIC)
                try {
                    require(cipher.size == plain.size + 16)
                    SshBossBinaryReply(MAGIC + salt + nonce + cipher, null)
                } finally { cipher.fill(0) }
            }
        } catch (failure: SshBossFailure) { SshBossBinaryReply(null, failure.code) }
        catch (_: Exception) { SshBossBinaryReply(null, "INVALID_FORMAT") }
        finally { key?.fill(0); plain?.fill(0) }
    }
    companion object {
        const val SALT_BYTES = 16
        const val NONCE_BYTES = 12
        private val MAGIC = "SSHBVLT2".encodeToByteArray()
    }
}
