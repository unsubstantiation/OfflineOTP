package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import javax.crypto.spec.SecretKeySpec

/**
 * The `SSHBVLT2` encrypted-vault container: framing, Argon2id key derivation, AES-256-GCM with
 * the magic as associated data, the `sessions.key`/`BackupBundle`/`sessions.ini` doctoring
 * paths, and the plaintext credential document round trip. This is the crypto boundary —
 * key material is wiped on every path, and exported bytes are wiped before the caller hands
 * them on.
 */
internal object SshBossVault {

    private val FILE_MAGIC = SshBossCredentials.FILE_MAGIC_TEXT.toByteArray(StandardCharsets.US_ASCII)

    /** True when [bytes] starts with the 8-byte `"SSHBVLT2"` encrypted credential-vault marker. */
    fun isEncryptedVault(bytes: ByteArray?): Boolean {
        if (bytes == null || bytes.size < FILE_MAGIC.size) return false
        for (index in FILE_MAGIC.indices) {
            if (bytes[index] != FILE_MAGIC[index]) return false
        }
        return true
    }

    /**
     * True when [bytes] is a plaintext `sessions.ini` (or a `BackupBundle` JSON missing
     * `sessions_key_b64`) that contains `sshboss1$` encrypted passwords requiring `sessions.key`.
     */
    fun needsSessionMasterKey(bytes: ByteArray?): Boolean {
        if (bytes == null || bytes.isEmpty() || bytes.size > SshBossCredentials.MAX_FILE_BYTES || isEncryptedVault(bytes)) {
            return false
        }
        val text = SshBossText.decodeUtf8OrNull(bytes) ?: return false
        val trimmed = text.trimStart('\uFEFF').trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.startsWith("{")) {
            return try {
                InputPolicy.jsonDepth(trimmed)
                val bundle = JSONObject(trimmed)
                val ini = bundle.optString("sessions_ini").orEmpty()
                val keyB64 = SshBossText.nonNullString(bundle, "sessions_key_b64")
                keyB64.isBlank() && SshBossIni.iniContainsSshBoss1Secret(ini)
            } catch (_: Exception) {
                false
            }
        }
        return SshBossIni.looksLikeSessionsIni(trimmed) && SshBossIni.iniContainsSshBoss1Secret(trimmed)
    }

    /**
     * Imports SSH keys and saved connections from any supported SSHBoss export:
     * - `SSHBVLT2` encrypted credential vault (requires [password]);
     * - plain UTF-8 key/session JSON array (explicit unencrypted export);
     * - `BackupBundle` JSON (`version = 1`, `sessions_ini`, optional `sessions_key_b64`);
     * - `sessions.ini` (with optional 32-byte raw/Base64 [masterKeyBytes] for `sshboss1$` secrets).
     */
    fun importBytes(
        bytes: ByteArray?,
        password: String? = null,
        masterKeyBytes: ByteArray? = null
    ): ArrayList<Entry> {
        require(bytes != null && bytes.isNotEmpty()) { "SSHBoss import file is empty" }
        require(bytes.size <= SshBossCredentials.MAX_FILE_BYTES) { "SSHBoss import exceeds 16 MiB" }
        if (isEncryptedVault(bytes)) {
            val requiredPassword = password ?: throw IllegalArgumentException("SSHBoss backup password required")
            return openVault(bytes, requiredPassword)
        }
        val text = SshBossText.decodeUtf8Strict(bytes, "SSHBoss import file is not valid UTF-8")
            .trimStart('\uFEFF')
        val trimmed = text.trim()
        require(trimmed.isNotEmpty()) { "SSHBoss import file is empty" }
        val callerKey = if (masterKeyBytes != null && masterKeyBytes.isNotEmpty()) {
            SshBoss1Codec.parseMasterKey(masterKeyBytes)
        } else null
        try {
            if (trimmed.startsWith("[")) {
                // Android's org.json accepts bare INI section names as JSON strings, so do
                // not use a lenient parser to distinguish the two formats. Credential arrays
                // start with an object (or an empty-array terminator, rejected by validation).
                // A real INI can use a numeric/quoted section name as well.
                if (SshBossIni.looksLikeSessionsIni(trimmed) && trimmed.lineSequence().any {
                        val line = it.trim(); !line.startsWith("[") && !line.startsWith("#") && !line.startsWith(";") && '=' in line
                    }) return SshBossIni.importSessionsIni(trimmed, callerKey)
                val next = trimmed.drop(1).trimStart()
                val jsonToken = next.firstOrNull()?.let { it in "{]\"[0123456789-" } == true ||
                    listOf("null", "true", "false").any { next.startsWith(it + "]") || next.startsWith(it + ",") }
                if (jsonToken || !SshBossIni.looksLikeSessionsIni(trimmed)) {
                    return importPlainDocument(trimmed)
                }
            }
            if (trimmed.startsWith("{")) {
                return SshBossIni.importBackupBundleJson(trimmed, callerKey)
            }
            require(SshBossIni.looksLikeSessionsIni(trimmed)) { "Unsupported SSHBoss file format" }
            return SshBossIni.importSessionsIni(trimmed, callerKey)
        } finally {
            callerKey?.fill(0)
        }
    }

    /**
     * Opens a SSHBoss `SSHBVLT2` encrypted credential vault and returns its serialized
     * [VaultJson] string (used so [EncryptedBackupCodec.open] can also restore SSHBoss `.json.aes`
     * exports seamlessly).
     */
    fun openVaultToJson(bytes: ByteArray, password: String): String {
        val entries = openVault(bytes, password)
        return try {
            VaultJson.entriesToString(entries)
        } finally {
            entries.forEach { it.destroy() }
        }
    }

    /**
     * Decrypts and validates a SSHBoss `SSHBVLT2` encrypted credential vault, enriching paired
     * `SSH_KEY` entries with their session/jump-host login password and connection host so both
     * the SSH Keys tab and the Passwords tab carry complete, usable credentials.
     */
    fun openVault(bytes: ByteArray, password: String): ArrayList<Entry> {
        require(com.fairuniversal.offlineotp.domain.CredentialDocumentCodec().encryptedSshBoss(bytes.take(8).toByteArray(), bytes.size)) { "Invalid SSHBoss vault framing" }
        require(bytes.size <= SshBossCredentials.MAX_FILE_BYTES) { "The SSHBoss credential vault exceeds 16 MiB" }
        require(isEncryptedVault(bytes)) { "Unsupported SSHBoss credential-vault format or version" }
        require(password.isNotEmpty() && password.length <= InputPolicy.MAX_TEXT_CHARS) {
            "Backup password must contain 1 to 1024 characters"
        }

        val salt = bytes.copyOfRange(FILE_MAGIC.size, FILE_MAGIC.size + SshBossCredentials.SALT_BYTES)
        val nonceStart = FILE_MAGIC.size + SshBossCredentials.SALT_BYTES
        val ciphertextStart = nonceStart + SshBossCredentials.NONCE_BYTES
        val nonce = bytes.copyOfRange(nonceStart, ciphertextStart)
        val ciphertext = bytes.copyOfRange(ciphertextStart, bytes.size)

        val keyBytes = Argon2id.deriveFromPassword(
            password = password,
            salt = salt,
            memoryKiB = SshBossCredentials.ARGON2_MEMORY_KIB,
            iterations = SshBossCredentials.ARGON2_ITERATIONS,
            parallelism = SshBossCredentials.ARGON2_PARALLELISM,
            tagLength = Constants.ARGON2_HASH_LENGTH
        )
        var plaintext: ByteArray? = null
        try {
            val secretKey = SecretKeySpec(keyBytes, "AES")
            plaintext = CryptoPrimitives.decryptWithAad(secretKey, nonce, ciphertext, FILE_MAGIC)
            val jsonText = SshBossText.decodeUtf8Strict(plaintext, "Invalid SSHBoss credential-vault UTF-8")
            return importPlainDocument(jsonText)
        } finally {
            keyBytes.fill(0)
            plaintext?.fill(0)
        }
    }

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
