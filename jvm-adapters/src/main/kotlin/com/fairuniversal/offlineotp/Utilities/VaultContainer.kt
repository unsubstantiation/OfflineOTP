package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.VaultProtocol
import com.fairuniversal.offlineotp.domain.ProtocolHeader
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/** Self-contained password vault. The entire versioned header is AES-GCM associated data.
 * No device secrets, application preferences or automatic-backup credentials belong here.
 * The AES-256 key is the lower half of the 64-byte Argon2id output.
 */
object VaultContainer {
    private val protocol = VaultProtocol()
    const val HEADER_BYTES = VaultProtocol.HEADER_BYTES
    const val OVERHEAD_BYTES = VaultProtocol.OVERHEAD_BYTES
    const val MAX_PLAINTEXT_BYTES = VaultProtocol.MAX_PLAINTEXT_BYTES

    class Header internal constructor(internal val descriptor: ProtocolHeader) {
        val bytes: ByteArray get() = descriptor.bytes()
        val salt: ByteArray get() = descriptor.salt()
        val memoryKiB: Int get() = descriptor.memoryKiB
        val iterations: Int get() = descriptor.iterations
        val parallelism: Int get() = descriptor.parallelism
        override fun toString() = "VaultContainerHeader(redacted)"
    }

    /** Recognize the family even on an unsupported version; no fallback on failure. */
    fun isContainer(data: ByteArray): Boolean = protocol.isVault(data)
    fun header(data: ByteArray): Header = Header(requireNotNull(protocol.vaultHeader(data, data.size).header) { "Invalid vault framing" })

    /** For the Android transaction, which stages a fresh header before it promotes the vault. */
    fun fromParameters(salt: ByteArray, memoryKiB: Int, iterations: Int, parallelism: Int): Header {
        return Header(requireNotNull(protocol.makeVaultHeader(salt, memoryKiB, iterations, parallelism).header) { "Invalid vault parameters" })
    }

    fun deriveKey(password: String, header: Header): SecretKey {
        val credentials = com.fairuniversal.offlineotp.domain.VaultPasswordCredentials(JvmVaultPasswordDerivation)
            .derive(password, header.descriptor)
        return try {
            val key = credentials.keyBytes()
            try { SecretKeySpec(key, "AES") } finally { key.fill(0) }
        } finally { credentials.destroy() }
    }

    fun open(password: String, data: ByteArray): ByteArray {
        val descriptor = header(data) // All bounds are checked before any expensive derivation.
        return openWithKey(deriveKey(password, descriptor), data)
    }

    fun openWithKey(key: SecretKey, data: ByteArray): ByteArray {
        val descriptor = header(data)
        requireKeySize(key)
        return CryptoPrimitives.decryptWithAad(key, data.copyOfRange(40, 52), data.copyOfRange(52, data.size), descriptor.bytes)
    }

    fun seal(key: SecretKey, header: Header, plaintext: ByteArray): ByteArray {
        require(plaintext.size in 1..MAX_PLAINTEXT_BYTES) { "Vault too large or empty" }
        val descriptor = header
        requireKeySize(key)
        val nonce = CryptoPrimitives.generateRandom(12)
        return descriptor.bytes + nonce + CryptoPrimitives.encryptWithAad(key, nonce, plaintext, descriptor.bytes)
    }

    private fun requireKeySize(key: SecretKey) {
        val raw = requireNotNull(key.encoded) { "A portable vault cannot use a device-only key" }
        try { require(raw.size == com.fairuniversal.offlineotp.domain.VaultPasswordCredentials.KEY_BYTES) { "Wrong vault key size" } }
        finally { raw.fill(0) }
    }
}

/** JVM execution capability. Common Kotlin owns algorithm policy, output validation and splitting. */
public object JvmVaultPasswordDerivation : com.fairuniversal.offlineotp.domain.VaultPasswordDerivation {
    override fun argon2id(password: String, salt: ByteArray, memoryKiB: Int, iterations: Int,
        parallelism: Int): ByteArray = Argon2id.deriveFromPassword(password, salt, memoryKiB,
            iterations, parallelism, com.fairuniversal.offlineotp.domain.VaultPasswordCredentials.DERIVED_BYTES)
}
