package com.fairuniversal.offlineotp.domain

/**
 * The one wire format for the FIDO PRF hardware-unlock record, shared by every build.
 *
 * A bounded, authenticated wrapper around an existing exportable vault key: the envelope carries the
 * credential ID, the PRF salt, a fresh nonce and AES-256-GCM ciphertext of the vault key under a
 * wrapping key derived as HMAC-SHA256(prf, "OfflineOTP hardware unlock key v1"). A FIDO2 PRF output
 * is never stored, and this is format support only — callers MUST obtain PRF from a real verified
 * hardware operation. It does not turn OATH codes, FIDO signatures, device IDs or passwords into
 * hardware PRF output.
 *
 * This class is the only implementation of those bytes: `core`'s `HardwareUnlockEnvelope` is the
 * JVM face over it (same bounds, same header, same derivation) and the iPhone reaches it through
 * `IosHardwareUnlockEnvelope`. Before it lived here the format was written twice — once in `:core`
 * and once in `OfflineOTPKit/HardwareUnlockEnvelope.swift` — agreeing only because the golden
 * vectors in `desktop/src/test/resources/golden/hardware-unlock-envelope.json` said so.
 *
 * All parsing bounds precede indexing and allocation. [open] returns owned vault-key bytes only on
 * authenticated decryption and `null` for any failure; there is no authentication-failure fallback
 * to another derivation or format.
 */
class HardwareUnlockEnvelopeCodec(private val engine: VaultCryptoEngine) {

    private class Parsed(val credentialId: ByteArray, val salt: ByteArray,
                         val nonce: ByteArray, val headerLength: Int)

    /** Fresh-nonce seal for production. The nonce comes from the engine's vetted entropy. */
    fun seal(credentialId: ByteArray, salt: ByteArray, prf: ByteArray, vaultKey: ByteArray): ByteArray =
        seal(credentialId, salt, prf, vaultKey, engine.random(NONCE_BYTES))

    /** Explicit nonce is for byte-identical golden vectors, never a production option. */
    fun seal(credentialId: ByteArray, salt: ByteArray, prf: ByteArray, vaultKey: ByteArray,
             nonce: ByteArray): ByteArray {
        require(credentialId.isNotEmpty() && credentialId.size <= MAX_CREDENTIAL_ID)
        require(salt.size == SALT_BYTES && prf.size == PRF_BYTES)
        require(vaultKey.size == 16 || vaultKey.size == 24 || vaultKey.size == 32)
        require(nonce.size == NONCE_BYTES)
        val header = header(credentialId, salt, nonce)
        val wrappingKey = derive(prf)
        try {
            // The engine prefixes its output with the nonce; the header already carries it.
            val sealed = engine.seal(vaultKey, wrappingKey, nonce, header)
            return try {
                require(sealed.size == NONCE_BYTES + vaultKey.size + TAG_BYTES)
                header + sealed.copyOfRange(NONCE_BYTES, sealed.size)
            } finally { sealed.fill(0) }
        } finally { wrappingKey.fill(0) }
    }

    fun request(envelope: ByteArray): HardwareUnlockEnvelopeRequest? {
        val parsed = parse(envelope) ?: return null
        return HardwareUnlockEnvelopeRequest(parsed.credentialId, parsed.salt)
    }

    /** Returns owned vault-key bytes only on authenticated decryption, or null for any failure. */
    fun open(envelope: ByteArray, prf: ByteArray): ByteArray? {
        if (prf.size != PRF_BYTES) return null
        val parsed = parse(envelope) ?: return null
        val wrappingKey = derive(prf)
        return try {
            val header = envelope.copyOfRange(0, parsed.headerLength)
            val sealed = parsed.nonce + envelope.copyOfRange(parsed.headerLength, envelope.size)
            val result = engine.open(sealed, wrappingKey, header)
            if (result.size == 16 || result.size == 24 || result.size == 32) result
            else { result.fill(0); null }
        } catch (failure: Exception) {
            // Any derivation, size or authentication failure is the same answer: no key.
            null
        } finally { wrappingKey.fill(0) }
    }

    private fun derive(prf: ByteArray): ByteArray = engine.hmacSha256(prf, DOMAIN)

    private fun header(credentialId: ByteArray, salt: ByteArray, nonce: ByteArray): ByteArray {
        val header = ByteArray(MAGIC.size + 2 + credentialId.size + SALT_BYTES + NONCE_BYTES)
        MAGIC.copyInto(header)
        header[MAGIC.size] = (credentialId.size shr 8).toByte()
        header[MAGIC.size + 1] = credentialId.size.toByte()
        credentialId.copyInto(header, MAGIC.size + 2)
        salt.copyInto(header, MAGIC.size + 2 + credentialId.size)
        nonce.copyInto(header, MAGIC.size + 2 + credentialId.size + SALT_BYTES)
        return header
    }

    private fun parse(value: ByteArray): Parsed? {
        // Bounds precede indexing/allocation: 83 bytes minimum, 1122 maximum, exactly as the
        // format has always stated on every build.
        val minHeader = MAGIC.size + 2 + 1 + SALT_BYTES + NONCE_BYTES
        if (value.size < minHeader + 16 + TAG_BYTES ||
            value.size > MAGIC.size + 2 + MAX_CREDENTIAL_ID + SALT_BYTES + NONCE_BYTES + 32 + TAG_BYTES) return null
        for (index in MAGIC.indices) if (value[index] != MAGIC[index]) return null
        val idLength = ((value[4].toInt() and 0xff) shl 8) or (value[5].toInt() and 0xff)
        if (idLength !in 1..MAX_CREDENTIAL_ID) return null
        val headerLength = MAGIC.size + 2 + idLength + SALT_BYTES + NONCE_BYTES
        val encryptedLength = value.size - headerLength
        if (encryptedLength != 16 + TAG_BYTES && encryptedLength != 24 + TAG_BYTES &&
            encryptedLength != 32 + TAG_BYTES) return null
        val id = value.copyOfRange(6, 6 + idLength)
        val salt = value.copyOfRange(6 + idLength, 6 + idLength + SALT_BYTES)
        val nonce = value.copyOfRange(headerLength - NONCE_BYTES, headerLength)
        return Parsed(id, salt, nonce, headerLength)
    }

    companion object {
        const val SALT_BYTES = 32
        const val PRF_BYTES = 32
        const val NONCE_BYTES = 12
        const val TAG_BYTES = 16
        const val MAX_CREDENTIAL_ID = 1024
        private val MAGIC = byteArrayOf(0x4f, 0x54, 0x50, 0x01)
        private val DOMAIN = "OfflineOTP hardware unlock key v1".encodeToByteArray()
    }
}

/** Public request parameters of a hardware-unlock record. The credential ID and salt are not secret. */
class HardwareUnlockEnvelopeRequest(val credentialId: ByteArray, val salt: ByteArray) {
    override fun toString(): String = "HardwareUnlockRequest(redacted)"
}
