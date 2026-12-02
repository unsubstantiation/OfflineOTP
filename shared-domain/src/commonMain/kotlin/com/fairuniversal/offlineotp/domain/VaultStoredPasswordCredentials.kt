package com.fairuniversal.offlineotp.domain

/** Reads the credential sidecar only for vaults without an authoritative self-contained header.
 * Inputs are borrowed snapshots. No settings mutation, file IO or alternate-KDF retry is allowed.
 */
class VaultStoredPasswordCredentials(private val passwords: VaultPasswordCredentials) {
    private val settings = VaultPasswordSettings()
    @Throws(Exception::class)
    fun authenticate(password: String, strings: Map<String, String>, integers: Map<String, Int>): VaultCredentials? {
        val metadata = settings.read(strings, integers)
        try {
            val verifier = settings.decode(strings["auth_credentials"])
            try {
                return passwords.authenticate(password, metadata.kdf, metadata.salt, verifier,
                    metadata.memoryKiB, metadata.iterations, metadata.parallelism)
            } finally { verifier.fill(0) }
        } finally { metadata.salt.fill(0) }
    }
    override fun toString() = "VaultStoredPasswordCredentials(redacted)"
}
