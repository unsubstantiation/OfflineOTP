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
 * Container metadata is authoritative: a container failure never tries sidecar credentials.
 * Outputs are available together only after authentication; callers destroy the result.
 */
class VaultPasswordOpen(private val passwords: VaultPasswordCredentials, private val crypto: VaultCryptoEngine) {
    private val protocol = VaultProtocol()
    private val containers = VaultContainerCrypto(crypto)
    private val stored = VaultStoredPasswordCredentials(passwords)
    fun open(password: String, bytes: ByteArray, strings: Map<String, String>, integers: Map<String, Int>): VaultPasswordOpenResult {
        if (password.isEmpty()) return failed(PersistenceReadFailure.AUTHENTICATION_FAILED)
        var credentials: VaultCredentials? = null
        var key: ByteArray? = null
        var plaintext: ByteArray? = null
        try {
            if (protocol.isVault(bytes)) {
                val header = protocol.vaultHeader(bytes, bytes.size).header ?: return failed(PersistenceReadFailure.CORRUPT)
                if (password.length > 1024) return failed(PersistenceReadFailure.AUTHENTICATION_FAILED)
                credentials = try { passwords.deriveHeader(password, header) }
                    catch (_: Exception) { return failed(PersistenceReadFailure.CORRUPT) }
                key = credentials.keyBytes()
                val opened = containers.open(bytes, key)
                try {
                    if (opened.failure != null) return failed(PersistenceReadFailure.AUTHENTICATION_FAILED)
                    plaintext = opened.bytes() ?: return failed(PersistenceReadFailure.CORRUPT)
                } finally { opened.destroy() }
            } else {
                credentials = try { stored.authenticate(password, strings, integers) }
                    catch (_: Exception) { return failed(PersistenceReadFailure.CORRUPT) }
                if (credentials == null) return failed(PersistenceReadFailure.AUTHENTICATION_FAILED)
                key = credentials.keyBytes()
                plaintext = try { crypto.open(bytes, key, byteArrayOf()) }
                    catch (_: Exception) { return failed(PersistenceReadFailure.AUTHENTICATION_FAILED) }
            }
            val result = VaultPasswordOpenResult(key, plaintext, null)
            key = null; plaintext = null
            return result
        } finally { credentials?.destroy(); key?.fill(0); plaintext?.fill(0) }
    }
    /** Explicit vault-copy opening: non-container bytes never enter legacy authentication.
     * Key material remains inside the shared result and is destroyed before plaintext escapes.
     */
    fun openContainer(password: String, bytes: ByteArray): VaultContainerCryptoResult {
        if (protocol.vaultHeader(bytes, bytes.size).header == null)
            return VaultContainerCryptoResult(null, VaultContainerCryptoFailure.FORMAT)
        val opened = open(password, bytes, emptyMap(), emptyMap())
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
