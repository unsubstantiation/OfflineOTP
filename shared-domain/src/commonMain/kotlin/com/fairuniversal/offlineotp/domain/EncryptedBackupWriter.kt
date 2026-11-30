package com.fairuniversal.offlineotp.domain

/** Platform crypto primitives only. Returned buffers belong to the writer; borrowed inputs must
 * not be retained or modified. seal returns nonce || ciphertext || tag (no AAD for this format).
 */
interface BackupEncryption {
    fun random(count: Int): ByteArray
    fun derive(password: String, salt: ByteArray, memoryKiB: Int, iterations: Int, parallelism: Int): ByteArray
    fun seal(plain: ByteArray, key: ByteArray, nonce: ByteArray): ByteArray
}

class VaultBackupEncryption(private val engine: VaultCryptoEngine) : BackupEncryption {
    override fun random(count: Int): ByteArray = engine.random(count)
    override fun derive(password: String, salt: ByteArray, memoryKiB: Int, iterations: Int, parallelism: Int): ByteArray =
        engine.argon2id(password, salt, memoryKiB, iterations, parallelism, 32)
    override fun seal(plain: ByteArray, key: ByteArray, nonce: ByteArray): ByteArray = engine.seal(plain, key, nonce, byteArrayOf())
}

/** Current OOTP export writer. Full vault copies must bypass this writer entirely.
 * Immutable password/document strings cannot promise physical zeroization.
 */
class EncryptedBackupWriter(private val crypto: BackupEncryption) {
    fun seal(password: String, document: String): ByteArray {
        require(password.length in 1..EntryMetadata.MAX_TEXT_CHARS)
        password.encodeToByteArray(throwOnInvalidSequence = true).fill(0)
        require(document.length <= VaultProtocol.MAX_DOCUMENT_BYTES - 58)
        val plain = document.encodeToByteArray(throwOnInvalidSequence = true)
        try {
            require(plain.size <= VaultProtocol.MAX_DOCUMENT_BYTES - 58)
            val salt = crypto.random(16)
            try {
                require(salt.size == 16)
                val nonce = crypto.random(12)
                try {
                    require(nonce.size == 12)
                    val header = checkNotNull(VaultProtocol().makeBackupHeader(salt, 65536, 3, 4).header).bytes()
                    val key = crypto.derive(password, salt, 65536, 3, 4)
                    try {
                        require(key.size == 32)
                        val encrypted = crypto.seal(plain, key, nonce)
                        try {
                            require(encrypted.size == plain.size + 28)
                            require(nonce.indices.all { encrypted[it] == nonce[it] })
                            return header + encrypted
                        } finally { encrypted.fill(0) }
                    } finally { key.fill(0) }
                } finally { nonce.fill(0) }
            } finally { salt.fill(0) }
        } finally { plain.fill(0) }
    }
    override fun toString() = "EncryptedBackupWriter(redacted)"
}
