package com.fairuniversal.offlineotp.domain

/** Execution capability only: return the fresh raw 64-byte Argon2id output, without splitting it.
 * Borrowed salt/password are not retained. Implementations may parallelize Argon lanes.
 */
fun interface VaultPasswordDerivation {
    @Throws(Exception::class)
    fun argon2id(password: String, salt: ByteArray, memoryKiB: Int, iterations: Int, parallelism: Int): ByteArray
}

/** One derived vault key. Callers copy it into its session/transaction owner, then destroy this. */
class VaultCredentials internal constructor(key: ByteArray) {
    private var ownedKey: ByteArray? = key
    fun keyBytes(): ByteArray = checkNotNull(ownedKey).copyOf()
    fun destroy() { ownedKey?.fill(0); ownedKey = null }
    override fun toString() = "VaultCredentials(redacted)"
}

/** Shared password-vault credential policy. The validated container header is the only source of
 * KDF parameters. The vault key is the lower half of the 64-byte output; the upper half is unused
 * and never leaves this owner. Returned credentials must be destroyed; inputs remain borrowed.
 */
class VaultPasswordCredentials(private val derivation: VaultPasswordDerivation) {
    @Throws(Exception::class)
    fun derive(password: String, header: ProtocolHeader): VaultCredentials {
        require(password.isNotEmpty() && password.length <= 1024)
        require(header.kdf == ProtocolKdf.ARGON2ID && header.keyBytes == KEY_BYTES)
        try { password.encodeToByteArray(throwOnInvalidSequence = true).fill(0) }
        catch (_: Exception) { throw IllegalArgumentException("Invalid vault password") }
        val salt = header.salt()
        try {
            val raw = derivation.argon2id(password, salt, header.memoryKiB, header.iterations, header.parallelism)
            return try {
                require(raw.size == DERIVED_BYTES)
                VaultCredentials(raw.copyOfRange(0, KEY_BYTES))
            } finally { raw.fill(0) }
        } finally { salt.fill(0) }
    }
    override fun toString() = "VaultPasswordCredentials(redacted)"
    companion object {
        const val DERIVED_BYTES = 64
        const val KEY_BYTES = 32
    }
}
