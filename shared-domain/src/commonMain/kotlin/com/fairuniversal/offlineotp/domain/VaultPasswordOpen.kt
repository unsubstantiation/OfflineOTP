package com.fairuniversal.offlineotp.domain

class VaultPasswordOpenResult internal constructor(
    private var ownedKey: ByteArray?, private var ownedPlaintext: ByteArray?, val failure: PersistenceReadFailure?
) {
    fun keyBytes(): ByteArray? = ownedKey?.copyOf()
    fun plaintextBytes(): ByteArray? = ownedPlaintext?.copyOf()
    fun destroy() { ownedKey?.fill(0); ownedPlaintext?.fill(0); ownedKey = null; ownedPlaintext = null }
    override fun toString() = "VaultPasswordOpenResult(redacted)"
}

/** Password authentication and byte decryption only. No file IO, mutation or session publication.
 * The container header is the only credential metadata. Outputs are available together only after
 * authentication; callers destroy the result.
 */
class VaultPasswordOpen(private val passwords: VaultPasswordCredentials, crypto: VaultCryptoEngine) {
    private val protocol = VaultProtocol()
    private val containers = VaultContainerCrypto(crypto)
    fun open(password: String, bytes: ByteArray): VaultPasswordOpenResult {
        if (password.isEmpty()) return failed(PersistenceReadFailure.AUTHENTICATION_FAILED)
        val header = protocol.vaultHeader(bytes, bytes.size).header ?: return failed(PersistenceReadFailure.CORRUPT)
        if (password.length > 1024) return failed(PersistenceReadFailure.AUTHENTICATION_FAILED)
        var credentials: VaultCredentials? = null
        var key: ByteArray? = null
        try {
            credentials = try { passwords.derive(password, header) }
                catch (_: Exception) { return failed(PersistenceReadFailure.CORRUPT) }
            key = credentials.keyBytes()
            val opened = containers.open(bytes, key)
            try {
                if (opened.failure != null) return failed(PersistenceReadFailure.AUTHENTICATION_FAILED)
                val result = VaultPasswordOpenResult(key, opened.bytes(), null)
                key = null
                return result
            } finally { opened.destroy() }
        } finally { credentials?.destroy(); key?.fill(0) }
    }
    /** Explicit vault-copy opening. Key material is destroyed before plaintext escapes. */
    fun openContainer(password: String, bytes: ByteArray): VaultContainerCryptoResult {
        if (protocol.vaultHeader(bytes, bytes.size).header == null)
            return VaultContainerCryptoResult(null, VaultContainerCryptoFailure.FORMAT)
        val opened = open(password, bytes)
        return try {
            if (opened.failure != null) VaultContainerCryptoResult(null,
                if (opened.failure == PersistenceReadFailure.AUTHENTICATION_FAILED) VaultContainerCryptoFailure.KEY
                else VaultContainerCryptoFailure.FORMAT)
            else VaultContainerCryptoResult(opened.plaintextBytes(), null)
        } finally { opened.destroy() }
    }
    private fun failed(value: PersistenceReadFailure) = VaultPasswordOpenResult(null, null, value)
    override fun toString() = "VaultPasswordOpen(redacted)"
}
