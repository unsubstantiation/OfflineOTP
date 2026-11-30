package com.fairuniversal.offlineotp.domain

/** ABP1 local credential framing, deliberately separate from encrypted export formats. */
class AutomaticBackupCredentials(private val crypto: VaultCryptoEngine) {
    fun seal(key: ByteArray, plaintext: ByteArray, nonce: ByteArray): ByteArray {
        require(validKey(key) && plaintext.size in 1..MAX_PLAINTEXT_BYTES && nonce.size == 12)
        val derived = crypto.hmacSha256(key, DOMAIN.encodeToByteArray())
        val header = MAGIC + nonce
        var sealed: ByteArray? = null
        try {
            sealed = crypto.seal(plaintext, derived, nonce, header)
            return MAGIC + sealed
        } finally { derived.fill(0); header.fill(0); sealed?.fill(0) }
    }
    fun sealRandom(key: ByteArray, plaintext: ByteArray): ByteArray {
        val nonce = crypto.random(12)
        return try { seal(key, plaintext, nonce) } finally { nonce.fill(0) }
    }
    fun open(key: ByteArray, encrypted: ByteArray): ByteArray {
        require(validKey(key) && encrypted.size in 33..MAX_RECORD_BYTES && encrypted.copyOfRange(0, 4).contentEquals(MAGIC))
        val derived = crypto.hmacSha256(key, DOMAIN.encodeToByteArray())
        val header = encrypted.copyOfRange(0, 16)
        val sealed = encrypted.copyOfRange(4, encrypted.size)
        return try { crypto.open(sealed, derived, header) }
        finally { derived.fill(0); header.fill(0); sealed.fill(0) }
    }
    private fun validKey(key: ByteArray) = key.size in listOf(16, 24, 32)
    override fun toString() = "AutomaticBackupCredentials(redacted)"
    companion object {
        const val MAX_PLAINTEXT_BYTES = 65536
        const val MAX_RECORD_BYTES = MAX_PLAINTEXT_BYTES + 32
        private const val DOMAIN = "OfflineOTP automatic backup credentials v1"
        private val MAGIC = byteArrayOf(0x41, 0x42, 0x50, 1)
    }
}

interface BackupCredentialRecord : PersistenceByteStore {
    /** Remove only this regular file (or succeed if missing); never follow a symlink. */
    @Throws(Exception::class) fun remove()
}

/** Owns configuration authentication/validation and verified persistence. Exceptions never authorize
 * deleting a wrong-key, malformed or ambiguously-written record. Immutable text cannot be wiped.
 */
class AutomaticBackupCredentialService(private val codec: AutomaticBackupCredentials) {
    fun save(store: BackupCredentialRecord, key: ByteArray, document: String) {
        val canonical = checkNotNull(AutomaticBackupConfigurationCodec().canonical(document))
        check(!store.hasPending().value)
        val plain = canonical.encodeToByteArray()
        var encrypted: ByteArray? = null
        var verified: ByteArray? = null
        var readback: ByteArray? = null
        try {
            encrypted = codec.sealRandom(key, plain)
            verified = codec.open(key, encrypted)
            check(verified.contentEquals(plain))
            store.writeAtomic(encrypted)
            readback = store.read()
            check(readback.contentEquals(encrypted))
        } finally { plain.fill(0); encrypted?.fill(0); verified?.fill(0); readback?.fill(0) }
    }
    fun load(store: BackupCredentialRecord, key: ByteArray): String? {
        if (!store.exists().value) return null
        val encrypted = store.read()
        var plaintext: ByteArray? = null
        return try {
            plaintext = codec.open(key, encrypted)
            checkNotNull(AutomaticBackupConfigurationCodec().canonical(plaintext.decodeToString(throwOnInvalidSequence = true)))
        } finally { encrypted.fill(0); plaintext?.fill(0) }
    }
    fun forget(store: BackupCredentialRecord) { store.remove() }
    override fun toString() = "AutomaticBackupCredentialService(redacted)"
}
