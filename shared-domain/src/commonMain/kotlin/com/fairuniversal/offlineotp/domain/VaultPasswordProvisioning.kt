package com.fairuniversal.offlineotp.domain

/** Staged metadata only: constructing this value never writes vault files.
 * The caller must destroy the key after copying it into its session/transaction owner.
 */
class VaultPasswordProvision internal constructor(private val credentials: VaultCredentials, private val header: ProtocolHeader) {
    fun keyBytes(): ByteArray = credentials.keyBytes()
    fun headerBytes(): ByteArray = header.bytes()
    fun destroy() = credentials.destroy()
    override fun toString() = "VaultPasswordProvision(redacted)"
}

/** Final fresh-password policy. Entropy and KDF execution are capabilities, not native policy. */
class VaultPasswordProvisioning(
    private val passwords: VaultPasswordCredentials,
    private val random: (Int) -> ByteArray
) {
    @Throws(Exception::class)
    fun provision(password: String): VaultPasswordProvision {
        val salt = random(VaultProtocol.SALT_BYTES)
        try {
            val header = requireNotNull(VaultProtocol().makeVaultHeader(salt, MEMORY_KIB, ITERATIONS, PARALLELISM).header) {
                "Invalid vault parameters"
            }
            return VaultPasswordProvision(passwords.derive(password, header), header)
        } finally { salt.fill(0) }
    }
    override fun toString() = "VaultPasswordProvisioning(redacted)"
    companion object {
        const val MEMORY_KIB = 65536
        const val ITERATIONS = 3
        const val PARALLELISM = 4
    }
}
