package com.fairuniversal.offlineotp.domain

/** Settings-to-descriptor policy. A descriptor is public metadata, not proof of authentication. */
class VaultPasswordSettings {
    @Throws(Exception::class)
    fun descriptor(strings: Map<String, String>, integers: Map<String, Int>): ByteArray {
        val metadata = read(strings, integers)
        return try {
            requireNotNull(VaultProtocol().makeVaultHeader(metadata.kdf, metadata.salt,
                metadata.memoryKiB, metadata.iterations, metadata.parallelism).header) {
                "Invalid vault password settings"
            }.bytes()
        } finally { metadata.salt.fill(0) }
    }

    internal fun read(strings: Map<String, String>, integers: Map<String, Int>): VaultPasswordMetadata {
        val kdf = strings["auth_kdf"].orEmpty().trim().lowercase().ifEmpty { "pbkdf2" }
        return VaultPasswordMetadata(decode(strings["auth_salt"]), kdf,
            integers["auth_memory_kib"] ?: 65536,
            integers["auth_iterations"] ?: if (kdf == "argon2id") 3 else 30000,
            integers["auth_parallelism"] ?: 4)
    }

    internal fun decode(text: String?): ByteArray {
        require(!text.isNullOrEmpty() && text.length <= VaultCryptoEngine.MAX_BYTES * 2)
        // Android's Base64 adds line breaks unless told not to, and reads past them; so does this.
        val normalized = text.filterNot { it in " \t\r\n" }.replace('-', '+').replace('_', '/')
        val padded = normalized.padEnd(normalized.length + (4 - normalized.length % 4) % 4, '=')
        val decoded = InterchangeEncoding.unbase64(padded)
        if (decoded.isEmpty()) { decoded.fill(0); throw IllegalArgumentException("Empty vault credential") }
        return decoded
    }
    override fun toString() = "VaultPasswordSettings(redacted)"
}

internal class VaultPasswordMetadata(val salt: ByteArray, val kdf: String,
    val memoryKiB: Int, val iterations: Int, val parallelism: Int)
