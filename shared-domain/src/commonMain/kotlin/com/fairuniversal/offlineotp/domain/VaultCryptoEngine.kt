package com.fairuniversal.offlineotp.domain

/** Only vetted primitive implementations/OS entropy belong behind this port. Buffers returned by
 * the provider are owned by the caller. Implementations must not modify borrowed inputs. */
interface VaultCryptoPrimitives {
    fun pbkdf2(password: ByteArray, salt: ByteArray, iterations: Int): ByteArray
    fun seal(key: ByteArray, nonce: ByteArray, plaintext: ByteArray, aad: ByteArray): ByteArray
    fun open(key: ByteArray, nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray
    fun sha256(input: ByteArray): ByteArray
    fun hmacSha256(key: ByteArray, input: ByteArray): ByteArray
    fun random(count: Int): ByteArray
}
class VaultCredentials internal constructor(key: ByteArray, verifier: ByteArray) {
    private var ownedKey: ByteArray? = key
    private var ownedVerifier: ByteArray? = verifier
    fun keyBytes(): ByteArray = checkNotNull(ownedKey).copyOf()
    fun verifierBytes(): ByteArray = checkNotNull(ownedVerifier).copyOf()
    fun destroy() { ownedKey?.fill(0); ownedVerifier?.fill(0); ownedKey = null; ownedVerifier = null }
    override fun toString() = "VaultCredentials(redacted)"
}

/** Shared active vault crypto policy. Wire format is nonce(12) || ciphertext || tag(16), with
 * explicit header AAD supplied by the format codec. No authentication failure fallback. */
class VaultCryptoEngine(private val primitives: VaultCryptoPrimitives) {
    fun argon2id(password: String, salt: ByteArray, memoryKiB: Int, iterations: Int, parallelism: Int, tagLength: Int): ByteArray {
        passwordCheck(password)
        val bytes = password.encodeToByteArray(throwOnInvalidSequence = true)
        return try { PortableArgon2id().derive(bytes, salt, memoryKiB, iterations, parallelism, tagLength) } finally { bytes.fill(0) }
    }
    fun argon2idCredentials(password: String, salt: ByteArray, memoryKiB: Int, iterations: Int, parallelism: Int): VaultCredentials =
        split(argon2id(password, salt, memoryKiB, iterations, parallelism, 64), 32)
    fun pbkdf2(password: String, salt: ByteArray, iterations: Int): ByteArray {
        passwordCheck(password); require(salt.size in 8..MAX_BYTES && iterations in 1..20_000_000)
        val bytes = password.encodeToByteArray(throwOnInvalidSequence = true)
        return try {
            val result = primitives.pbkdf2(bytes, salt, iterations)
            if (result.size != 32) { result.fill(0); throw IllegalArgumentException("Invalid derivation result") }
            result
        } finally { bytes.fill(0) }
    }
    fun credentials(password: String, salt: ByteArray, iterations: Int): VaultCredentials = split(pbkdf2(password, salt, iterations), 16)
    fun seal(plaintext: ByteArray, key: ByteArray, nonce: ByteArray, aad: ByteArray): ByteArray {
        keyCheck(key); require(nonce.size == 12 && plaintext.size <= MAX_BYTES && aad.size <= MAX_BYTES)
        val ciphertext = primitives.seal(key, nonce, plaintext, aad)
        return try { require(ciphertext.size == plaintext.size + 16); nonce + ciphertext }
        finally { ciphertext.fill(0) }
    }
    fun sealRandom(plaintext: ByteArray, key: ByteArray): ByteArray {
        keyCheck(key); require(plaintext.size <= MAX_BYTES)
        val nonce = random(12)
        return try { seal(plaintext, key, nonce, byteArrayOf()) } finally { nonce.fill(0) }
    }
    fun open(sealed: ByteArray, key: ByteArray, aad: ByteArray): ByteArray {
        keyCheck(key); require(sealed.size in 28..(MAX_BYTES + 28) && aad.size <= MAX_BYTES)
        val nonce = sealed.copyOfRange(0, 12); val ciphertext = sealed.copyOfRange(12, sealed.size)
        return try {
            val result = primitives.open(key, nonce, ciphertext, aad)
            if (result.size != sealed.size - 28) { result.fill(0); throw IllegalArgumentException("Invalid plaintext result") }
            result
        } finally { nonce.fill(0); ciphertext.fill(0) }
    }
    fun sha256(input: ByteArray): ByteArray { require(input.size <= MAX_BYTES); return checkedDigest(primitives.sha256(input)) }
    fun hmacSha256(key: ByteArray, input: ByteArray): ByteArray {
        require(key.isNotEmpty() && key.size <= MAX_BYTES && input.size <= MAX_BYTES)
        return checkedDigest(primitives.hmacSha256(key, input))
    }
    fun random(count: Int): ByteArray {
        require(count in 0..MAX_BYTES)
        if (count == 0) return byteArrayOf()
        val result = primitives.random(count)
        if (result.size != count) { result.fill(0); throw IllegalArgumentException("Entropy unavailable") }
        return result
    }
    fun constantTimeEquals(left: ByteArray, right: ByteArray): Boolean {
        if (left.size != right.size) return false
        var difference = 0
        for (index in left.indices) difference = difference or (left[index].toInt() xor right[index].toInt())
        return difference == 0
    }
    private fun checkedDigest(result: ByteArray): ByteArray {
        if (result.size != 32) { result.fill(0); throw IllegalArgumentException("Invalid digest result") }
        return result
    }
    private fun split(derived: ByteArray, half: Int): VaultCredentials = try {
        require(derived.size == half * 2)
        VaultCredentials(derived.copyOfRange(0, half), derived.copyOfRange(half, derived.size))
    } finally { derived.fill(0) }
    private fun passwordCheck(password: String) { require(password.isNotEmpty() && password.length <= 1024) }
    private fun keyCheck(key: ByteArray) { require(key.size in listOf(16, 24, 32)) }
    override fun toString() = "VaultCryptoEngine(redacted)"
    companion object { const val MAX_BYTES = PortableInputLimits.MAX_DOCUMENT_BYTES }
}
