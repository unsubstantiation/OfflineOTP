package com.fairuniversal.offlineotp.domain

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/** Staged metadata only: constructing this value never publishes settings or writes vault files.
 * The caller must destroy the key after copying it into its session/transaction owner.
 */
class VaultPasswordProvision internal constructor(
    private val credentials: VaultCredentials,
    val strings: Map<String, String>,
    val integers: Map<String, Int>
) {
    fun keyBytes(): ByteArray = credentials.keyBytes()
    fun destroy() = credentials.destroy()
    override fun toString() = "VaultPasswordProvision(redacted)"
}

/** Final fresh-password policy. Entropy and KDF execution are capabilities, not native policy. */
class VaultPasswordProvisioning(
    private val passwords: VaultPasswordCredentials,
    private val random: (Int) -> ByteArray
) {
    @OptIn(ExperimentalEncodingApi::class)
    @Throws(Exception::class)
    fun provision(password: String): VaultPasswordProvision {
        val salt = random(16)
        try {
            require(salt.size == 16)
            val credentials = passwords.derive(password, "argon2id", salt, 65536, 3, 4)
            try {
                val verifier = credentials.verifierBytes()
                val encodedVerifier = try { Base64.UrlSafe.encode(verifier) } finally { verifier.fill(0) }
                return VaultPasswordProvision(credentials, mapOf(
                    "auth_method" to "password", "encryption" to "password", "auth_kdf" to "argon2id",
                    "auth_credentials" to encodedVerifier, "auth_salt" to Base64.UrlSafe.encode(salt)
                ), mapOf("auth_memory_kib" to 65536, "auth_iterations" to 3, "auth_parallelism" to 4))
            } catch (failure: Exception) { credentials.destroy(); throw failure }
        } finally { salt.fill(0) }
    }
    override fun toString() = "VaultPasswordProvisioning(redacted)"
}
