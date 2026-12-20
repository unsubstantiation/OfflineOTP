package com.fairuniversal.offlineotp.domain

/**
 * The Swift face of the shared hardware-unlock envelope format. The format and every bound live in
 * [HardwareUnlockEnvelopeCodec]; this class exists only so the host can pass bytes across the
 * framework boundary without constructing a primitives provider (the Apple primitives are internal
 * to this source set). `seal` declares its failures so Swift can catch them; `request` and `open`
 * answer with `null` for every rejection, exactly as the shared codec does.
 */
class IosHardwareUnlockEnvelope {
    private val codec = HardwareUnlockEnvelopeCodec(VaultCryptoEngine(AppleVaultCryptoPrimitives()))

    @Throws(Exception::class)
    fun seal(credentialId: ByteArray, salt: ByteArray, prf: ByteArray, vaultKey: ByteArray): ByteArray =
        codec.seal(credentialId, salt, prf, vaultKey)

    /** Explicit nonce for the byte-identical golden vectors, never a production option. */
    @Throws(Exception::class)
    fun sealWithNonce(credentialId: ByteArray, salt: ByteArray, prf: ByteArray, vaultKey: ByteArray,
                      nonce: ByteArray): ByteArray =
        codec.seal(credentialId, salt, prf, vaultKey, nonce)

    fun request(envelope: ByteArray): HardwareUnlockEnvelopeRequest? = codec.request(envelope)

    fun open(envelope: ByteArray, prf: ByteArray): ByteArray? = codec.open(envelope, prf)
}
