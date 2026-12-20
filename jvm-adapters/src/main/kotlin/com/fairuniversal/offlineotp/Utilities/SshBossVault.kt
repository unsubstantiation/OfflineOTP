package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import javax.crypto.spec.SecretKeySpec

/** JVM cryptographic adapter for current backup import; existing credential export stays separate. */
internal object SshBossVault {

    private val FILE_MAGIC = SshBossCredentials.FILE_MAGIC_TEXT.toByteArray(StandardCharsets.US_ASCII)

    /** Current authenticated category backups; no old container/plaintext/INI fallback. */
    fun isEncryptedVault(bytes: ByteArray?): Boolean = bytes != null &&
        com.fairuniversal.offlineotp.domain.SshBossBackupReader.hasHeader(bytes)

    fun needsSessionMasterKey(bytes: ByteArray?): Boolean = false

    private val backupReader = com.fairuniversal.offlineotp.domain.SshBossBackupReader(
        object : com.fairuniversal.offlineotp.domain.SshBossBackupCrypto {
            override fun derive(password: String, salt: ByteArray): ByteArray = Argon2id.deriveFromPassword(
                password, salt, SshBossCredentials.ARGON2_MEMORY_KIB, SshBossCredentials.ARGON2_ITERATIONS,
                SshBossCredentials.ARGON2_PARALLELISM, Constants.ARGON2_HASH_LENGTH)
            override fun open(key: ByteArray, nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray =
                CryptoPrimitives.decryptWithAad(SecretKeySpec(key, "AES"), nonce, ciphertext, aad)
        })

    fun importBytes(bytes: ByteArray?, password: String? = null, masterKeyBytes: ByteArray? = null): ArrayList<Entry> {
        require(masterKeyBytes == null) { "SSHBoss backups do not use sessions.key" }
        require(bytes != null)
        val reply = backupReader.open(bytes, password)
        val document = reply.json ?: throw IllegalArgumentException("SSHBoss backup import failed: ${reply.error}")
        return VaultJson.stringToEntries(document)
    }

    fun openVaultToJson(bytes: ByteArray, password: String): String =
        backupReader.open(bytes, password).json ?: throw IllegalArgumentException("Invalid SSHBoss backup")

    fun openVault(bytes: ByteArray, password: String): ArrayList<Entry> = importBytes(bytes, password)

    /**
     * Encrypts all `SSH_KEY` and `PASSWORD` entries from [entries] in SSHBoss's `SSHBVLT2`
     * Argon2id + AES-256-GCM interchange format, ready for `Options → Credential vault → Import`
     * in SSHBoss.
     */
    fun exportVault(
        entries: List<Entry>,
        password: String,
        salt: ByteArray = CryptoPrimitives.generateRandom(SshBossCredentials.SALT_BYTES),
        nonce: ByteArray = CryptoPrimitives.generateRandom(SshBossCredentials.NONCE_BYTES)
    ): ByteArray {
        require(password.isNotEmpty() && password.length <= InputPolicy.MAX_TEXT_CHARS) {
            "Backup password must contain 1 to 1024 characters"
        }
        require(salt.size == SshBossCredentials.SALT_BYTES) { "SSHBoss salt must be $SshBossCredentials.SALT_BYTES bytes" }
        require(nonce.size == SshBossCredentials.NONCE_BYTES) { "SSHBoss nonce must be $SshBossCredentials.NONCE_BYTES bytes" }

        val plainBytes = exportPlain(entries)
        val keyBytes = Argon2id.deriveFromPassword(
            password = password,
            salt = salt,
            memoryKiB = SshBossCredentials.ARGON2_MEMORY_KIB,
            iterations = SshBossCredentials.ARGON2_ITERATIONS,
            parallelism = SshBossCredentials.ARGON2_PARALLELISM,
            tagLength = Constants.ARGON2_HASH_LENGTH
        )
        try {
            require(plainBytes.size <= SshBossCredentials.MAX_FILE_BYTES) { "The credential vault exceeds 16 MiB" }
            val secretKey = SecretKeySpec(keyBytes, "AES")
            val ciphertext = CryptoPrimitives.encryptWithAad(secretKey, nonce, plainBytes, FILE_MAGIC)
            val total = FILE_MAGIC.size.toLong() + SshBossCredentials.SALT_BYTES + SshBossCredentials.NONCE_BYTES + ciphertext.size
            require(total <= SshBossCredentials.MAX_FILE_BYTES) { "The encrypted vault exceeds 16 MiB" }
            return ByteBuffer.allocate(total.toInt())
                .put(FILE_MAGIC)
                .put(salt)
                .put(nonce)
                .put(ciphertext)
                .array()
        } finally {
            plainBytes.fill(0)
            keyBytes.fill(0)
        }
    }

    /** Explicit unencrypted export. Callers must obtain informed opt-in; never infer from a blank password. */
    fun exportPlain(entries: List<Entry>): ByteArray {
        val credentials = entries.filter { it.isSshKey() || it.isPassword() }
        require(credentials.isNotEmpty()) { "There are no SSH keys or login credentials to export" }
        require(credentials.size <= InputPolicy.MAX_ENTRIES) {
            "The vault exceeds OfflineOTP's ${InputPolicy.MAX_ENTRIES}-entry limit"
        }

        // Preserve complete records and exact PWD1 payloads, not a native reconstruction
        // of selected fields. This also retains future SSHBoss export extensions.
        return requireNotNull(com.fairuniversal.offlineotp.domain.SshBossInterchangeCodec()
            .exportPlain(VaultJson.entriesToString(credentials))) { "Invalid SSHBoss credential document" }
    }

    private fun importPlainDocument(text: String): ArrayList<Entry> {
        // Interpret the same document on Android/desktop and iOS. Native row reconstruction
        // used to discard opaque entry extensions and duplicate the key/session association rules.
        val document = com.fairuniversal.offlineotp.domain.SshBossInterchangeCodec().importDocument(text)
        return VaultJson.stringToEntries(document)
    }
}
