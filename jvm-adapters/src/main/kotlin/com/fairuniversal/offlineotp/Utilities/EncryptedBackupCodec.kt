package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.VaultProtocol
import com.fairuniversal.offlineotp.domain.BackupEncryption
import com.fairuniversal.offlineotp.domain.EncryptedBackupWriter

/**
 * Password-encrypted backup framing, shared by the Android app and the desktop client so an
 * encrypted backup produced on either platform is byte-compatible.
 *
 * Current writer format (Argon2id v1.3 + AES-256-GCM):
 * `["OOTP"][0x01][4-byte BE memoryKiB][4-byte BE iterations][1-byte parallelism][16-byte salt][12-byte GCM nonce][ciphertext][16-byte tag]`.
 *
 * The legacy PBKDF2-HMAC-SHA1 framing (`[4-byte BE iterations][12-byte salt][12-byte GCM nonce][ciphertext][16-byte tag]`)
 * is still readable, but it is no longer an OfflineOTP backup: nothing here writes it, and the old
 * OfflineOTP export that did is retired. Selecting `offlineotp` refuses it; an unselected (`auto`) restore
 * reads it as the andOTP 0.6.3+ backup it is identical to, which is also the only explicit route to it.
 * The other two andOTP shapes — unencrypted JSON and the pre-0.6.3 headerless SHA-256 framing — are not
 * supported at all, so no reader for them exists here or anywhere above this layer.
 */
object EncryptedBackupCodec {

    /**
     * Encrypts [plain] under Argon2id (`64 MiB, t=3, p=4`) with a fresh 16-byte salt and 12-byte
     * AES-GCM nonce. Throws on an empty password or a crypto failure.
     */
    @JvmStatic
    fun seal(password: String, plain: String): ByteArray {
        return EncryptedBackupWriter(object : BackupEncryption {
            override fun random(count: Int) = CryptoPrimitives.generateRandom(count)
            override fun derive(password: String, salt: ByteArray, memoryKiB: Int, iterations: Int, parallelism: Int): ByteArray =
                Argon2id.deriveFromPassword(password, salt, memoryKiB, iterations, parallelism, 32)
            override fun seal(plain: ByteArray, key: ByteArray, nonce: ByteArray): ByteArray {
                val secret = javax.crypto.spec.SecretKeySpec(key, "AES")
                return try {
                    val encrypted = CryptoPrimitives.encrypt(secret, javax.crypto.spec.IvParameterSpec(nonce), plain)
                    try { nonce + encrypted } finally { encrypted.fill(0) }
                } finally { runCatching { secret.destroy() } }
            }
        }).seal(password, plain)
    }

    /** Explicit full-restore dispatch. Never retry another format after an authentication failure.
     * andOTP v0.9.0 uses BE32 iterations + 12 salt bytes + AES-256-GCM nonce/ciphertext/tag.
     *
     * The routing and the two openers are [BackupDocumentOpen] in this repository's shared domain: the
     * desktop and the iPhone restore the same bytes with the same code, and this object is only the
     * JVM doorway to it plus the entry check below.
     */
    @JvmStatic
    fun openSelected(password: String, data: ByteArray, format: String): String {
        val result = shared.open(password, data, format)
        val text = result.take() ?: throw failure(result.failure)
        // Reject unrelated authenticated documents/partial entry arrays before any vault mutation.
        val entries = com.fairuniversal.offlineotp.Database.VaultJson.stringToEntries(text)
        try { require(entries.toHashSet().size == entries.size) { "Duplicate backup accounts" } }
        finally { entries.forEach { it.destroy() } }
        return text
    }

    /**
     * Decrypts an Argon2id or legacy PBKDF2 password backup without asking the user to name a family.
     * A wrong password or tampered bytes surface as `javax.crypto.AEADBadTagException` (a
     * `GeneralSecurityException`); truncated or out-of-bounds framing throws
     * `IllegalArgumentException`.
     *
     * A SSHBoss `.json.aes` vault is not a portable backup — it carries an interoperable header this
     * app does not read portably — so it keeps its JVM reader here rather than in the shared domain.
     */
    @JvmStatic
    fun open(password: String, data: ByteArray): String {
        if (VaultProtocol().isSshBoss(data)) return SshBossCredentials.openVaultToJson(data, password)
        val result = shared.open(password, data, "auto")
        return result.take() ?: throw failure(result.failure)
    }

    /** One reader for every host; the JVM supplies its primitives and nothing else. */
    private val shared = com.fairuniversal.offlineotp.domain.BackupDocumentOpen(
        com.fairuniversal.offlineotp.domain.VaultCryptoEngine(JvmVaultCryptoPrimitives))

    /** Maps a shared failure onto this object's long-standing exception contract. */
    private fun failure(value: com.fairuniversal.offlineotp.domain.BackupDocumentFailure?): Exception = when (value) {
        // The tag failing is the wrong password, and callers catch GeneralSecurityException for it.
        com.fairuniversal.offlineotp.domain.BackupDocumentFailure.PASSWORD ->
            javax.crypto.AEADBadTagException("Backup authentication failed")
        com.fairuniversal.offlineotp.domain.BackupDocumentFailure.SIZE -> IllegalArgumentException("Invalid backup size")
        com.fairuniversal.offlineotp.domain.BackupDocumentFailure.FORMAT -> IllegalArgumentException("Wrong backup format")
        com.fairuniversal.offlineotp.domain.BackupDocumentFailure.PARAMETERS ->
            IllegalArgumentException("Invalid backup password")
        com.fairuniversal.offlineotp.domain.BackupDocumentFailure.TEXT -> IllegalArgumentException("Backup is not valid UTF-8")
        else -> IllegalArgumentException("Invalid backup framing")
    }
}
