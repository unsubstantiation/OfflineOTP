package com.fairuniversal.offlineotp.domain

/** Execution capability only: return a fresh raw KDF output, without splitting or verifying it.
 * Borrowed salt/password are not retained. Implementations may parallelize Argon lanes.
 */
interface VaultPasswordDerivation {
    @Throws(Exception::class)
    fun argon2id(password: String, salt: ByteArray, memoryKiB: Int, iterations: Int, parallelism: Int): ByteArray
    @Throws(Exception::class)
    fun pbkdf2(password: String, salt: ByteArray, iterations: Int): ByteArray
}

/** Shared password-vault credential policy, including legacy verifier authentication. Unknown KDFs
 * never fall back. Returned credentials must be destroyed; inputs remain borrowed and unchanged.
 */
class VaultPasswordCredentials(private val derivation: VaultPasswordDerivation) {
    @Throws(Exception::class)
    fun derive(password: String, kdf: String, salt: ByteArray, memoryKiB: Int, iterations: Int,
        parallelism: Int): VaultCredentials {
        require(password.isNotEmpty() && password.length <= 1024)
        val checked = try { password.encodeToByteArray(throwOnInvalidSequence = true) }
        catch (_: Exception) { throw IllegalArgumentException("Invalid vault password") }
        checked.fill(0)
        val algorithm = kdf.trim().lowercase().ifEmpty { "pbkdf2" }
        val half = when (algorithm) {
            "argon2id" -> {
                require(KdfPolicy.validArgon(salt.size, memoryKiB, iterations, parallelism, 64))
                32
            }
            "pbkdf2" -> {
                require(salt.size in 8..VaultCryptoEngine.MAX_BYTES && iterations in 1..KdfPolicy.MAX_VAULT_PBKDF2)
                16
            }
            else -> throw IllegalArgumentException("Unsupported vault KDF")
        }
        val raw = if (algorithm == "argon2id") derivation.argon2id(password, salt, memoryKiB, iterations, parallelism)
            else derivation.pbkdf2(password, salt, iterations)
        return try {
            require(raw.size == half * 2)
            VaultCredentials(raw.copyOfRange(0, half), raw.copyOfRange(half, raw.size))
        } finally { raw.fill(0) }
    }

    /** The validated self-contained descriptor, not sidecar settings, is authoritative. */
    @Throws(Exception::class)
    fun deriveHeader(password: String, header: ProtocolHeader): VaultCredentials {
        val salt = header.salt()
        return try {
            derive(password, if (header.kdf == ProtocolKdf.ARGON2ID) "argon2id" else "pbkdf2",
                salt, header.memoryKiB, header.iterations, header.parallelism)
        } finally { salt.fill(0) }
    }

    /** Native callers pass the exact public header, never unpacked parameters or sidecar defaults. */
    @Throws(Exception::class)
    fun deriveDescriptor(password: String, bytes: ByteArray): VaultCredentials {
        val header = requireNotNull(VaultProtocol().vaultDescriptor(bytes).header) { "Invalid vault descriptor" }
        return deriveHeader(password, header)
    }

    /** Null means a wrong verifier, not permission to try a different KDF or key. */
    @Throws(Exception::class)
    fun authenticate(password: String, kdf: String, salt: ByteArray, verifier: ByteArray,
        memoryKiB: Int, iterations: Int, parallelism: Int): VaultCredentials? {
        val credentials = derive(password, kdf, salt, memoryKiB, iterations, parallelism)
        val expected = credentials.verifierBytes()
        val matches = try {
            if (expected.size != verifier.size) false else {
                var difference = 0
                for (index in expected.indices) difference = difference or (expected[index].toInt() xor verifier[index].toInt())
                difference == 0
            }
        } finally { expected.fill(0) }
        if (!matches) { credentials.destroy(); return null }
        return credentials
    }
    override fun toString() = "VaultPasswordCredentials(redacted)"
}
