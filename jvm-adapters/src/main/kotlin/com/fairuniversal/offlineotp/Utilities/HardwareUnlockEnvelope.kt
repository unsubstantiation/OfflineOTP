package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.HardwareUnlockEnvelopeCodec
import com.fairuniversal.offlineotp.domain.VaultCryptoEngine
import java.security.SecureRandom

/**
 * The JVM face of the hardware-unlock envelope. The wire format itself — bounds, header layout,
 * the HMAC wrapping-key derivation and the authenticated open — is owned by
 * `com.fairuniversal.offlineotp.domain.HardwareUnlockEnvelopeCodec` in `:shared-domain`, the same
 * implementation the iPhone runs; this object keeps the historical API its callers already use
 * ([SALT_BYTES], [PRF_BYTES], [Request], the injectable [SecureRandom]) and projects nothing else.
 *
 * A bounded, authenticated wrapper for an existing exportable vault key. A FIDO2 PRF output is
 * never stored. This is an alternative unlock path, not a second factor for password unlock.
 */
object HardwareUnlockEnvelope {
    const val SALT_BYTES = HardwareUnlockEnvelopeCodec.SALT_BYTES
    const val PRF_BYTES = HardwareUnlockEnvelopeCodec.PRF_BYTES
    private const val NONCE_BYTES = HardwareUnlockEnvelopeCodec.NONCE_BYTES
    private val codec = HardwareUnlockEnvelopeCodec(VaultCryptoEngine(JvmVaultCryptoPrimitives))

    /** Public request parameters. The credential ID and PRF salt are not secret. */
    class Request constructor(val credentialId: ByteArray, val salt: ByteArray) {
        override fun toString(): String = "HardwareUnlockRequest(redacted)"
    }

    fun seal(credentialId: ByteArray, salt: ByteArray, prf: ByteArray, vaultKey: ByteArray,
             random: SecureRandom = SecureRandom()): ByteArray {
        val nonce = ByteArray(NONCE_BYTES).also(random::nextBytes)
        return codec.seal(credentialId, salt, prf, vaultKey, nonce)
    }

    fun request(envelope: ByteArray): Request? =
        codec.request(envelope)?.let { Request(it.credentialId, it.salt) }

    /** Returns owned vault-key bytes only on authenticated decryption, or null for any failure. */
    fun open(envelope: ByteArray, prf: ByteArray): ByteArray? = codec.open(envelope, prf)
}
