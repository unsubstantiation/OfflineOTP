package com.fairuniversal.offlineotp.domain

/** Stable outcomes for platform error projection; no native framing fallback. */
enum class VaultContainerCryptoFailure { FORMAT, KEY, INPUT, CRYPTO }
class VaultContainerCryptoResult internal constructor(
    private var ownedBytes: ByteArray?, val failure: VaultContainerCryptoFailure?
) {
    fun bytes(): ByteArray? = ownedBytes?.copyOf()
    fun destroy() { ownedBytes?.fill(0); ownedBytes = null }
    override fun toString() = "VaultContainerCryptoResult(redacted)"
}

/** Container wire/crypto orchestration. Inputs remain borrowed; caller destroys returned output.
 * No files, settings, model decoding or password authority live here.
 */
class VaultContainerCrypto(private val crypto: VaultCryptoEngine) {
    private val protocol = VaultProtocol()
    fun open(bytes: ByteArray, key: ByteArray): VaultContainerCryptoResult {
        val header = protocol.vaultHeader(bytes, bytes.size).header ?: return failure(VaultContainerCryptoFailure.FORMAT)
        if (key.size != header.keyBytes) return failure(VaultContainerCryptoFailure.KEY)
        val sealed = bytes.copyOfRange(header.encryptedOffset, bytes.size)
        val aad = header.bytes()
        return try {
            VaultContainerCryptoResult(crypto.open(sealed, key, aad), null)
        } catch (_: Exception) { failure(VaultContainerCryptoFailure.CRYPTO) }
        finally { sealed.fill(0); aad.fill(0) }
    }
    fun seal(plaintext: ByteArray, key: ByteArray, descriptor: ByteArray): VaultContainerCryptoResult {
        if (plaintext.isEmpty() || plaintext.size > VaultProtocol.MAX_DOCUMENT_BYTES - VaultProtocol.OVERHEAD_BYTES)
            return failure(VaultContainerCryptoFailure.INPUT)
        val header = protocol.vaultDescriptor(descriptor).header ?: return failure(VaultContainerCryptoFailure.INPUT)
        if (key.size != header.keyBytes) return failure(VaultContainerCryptoFailure.INPUT)
        val aad = header.bytes()
        var nonce: ByteArray? = null
        var sealed: ByteArray? = null
        return try {
            nonce = crypto.random(12)
            sealed = crypto.seal(plaintext, key, nonce, aad)
            VaultContainerCryptoResult(aad + sealed, null)
        } catch (_: Exception) { failure(VaultContainerCryptoFailure.CRYPTO) }
        finally { nonce?.fill(0); sealed?.fill(0); aad.fill(0) }
    }
    private fun failure(value: VaultContainerCryptoFailure) = VaultContainerCryptoResult(null, value)
    override fun toString() = "VaultContainerCrypto(redacted)"
}
