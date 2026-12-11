package com.fairuniversal.offlineotp.Utilities

import org.json.JSONArray
import org.json.JSONObject
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import javax.crypto.spec.SecretKeySpec

/**
 * The `LSCPVLT2` encrypted-vault container: framing, Argon2id key derivation, AES-256-GCM with
 * the magic as associated data, the `sessions.key`/`BackupBundle`/`sessions.ini` doctoring
 * paths, and the plaintext credential document round trip. This is the crypto boundary —
 * key material is wiped on every path, and exported bytes are wiped before the caller hands
 * them on.
 */
internal object LinScpVault {

    private val FILE_MAGIC = LinScpCredentials.FILE_MAGIC_TEXT.toByteArray(StandardCharsets.US_ASCII)

    /** True when [bytes] starts with the 8-byte `"LSCPVLT2"` encrypted credential-vault marker. */
    fun isEncryptedVault(bytes: ByteArray?): Boolean {
        if (bytes == null || bytes.size < FILE_MAGIC.size) return false
        for (index in FILE_MAGIC.indices) {
            if (bytes[index] != FILE_MAGIC[index]) return false
        }
        return true
    }

    /**
     * True when [bytes] is a plaintext `sessions.ini` (or a `BackupBundle` JSON missing
     * `sessions_key_b64`) that contains `lscp1$` encrypted passwords requiring `sessions.key`.
     */
    fun needsSessionMasterKey(bytes: ByteArray?): Boolean {
        if (bytes == null || bytes.isEmpty() || bytes.size > LinScpCredentials.MAX_FILE_BYTES || isEncryptedVault(bytes)) {
            return false
        }
        val text = LinScpText.decodeUtf8OrNull(bytes) ?: return false
        val trimmed = text.trimStart('\uFEFF').trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.startsWith("{")) {
            return try {
                InputPolicy.jsonDepth(trimmed)
                val bundle = JSONObject(trimmed)
                val ini = bundle.optString("sessions_ini").orEmpty()
                val keyB64 = LinScpText.nonNullString(bundle, "sessions_key_b64")
                keyB64.isBlank() && LinScpIni.iniContainsLscp1Secret(ini)
            } catch (_: Exception) {
                false
            }
        }
        return LinScpIni.looksLikeSessionsIni(trimmed) && LinScpIni.iniContainsLscp1Secret(trimmed)
    }

    /**
     * Imports SSH keys and saved connections from any supported LinSCP export:
     * - `LSCPVLT2` encrypted credential vault (requires [password]);
     * - plain UTF-8 key/session JSON array (explicit unencrypted export);
     * - `BackupBundle` JSON (`version = 1`, `sessions_ini`, optional `sessions_key_b64`);
     * - `sessions.ini` (with optional 32-byte raw/Base64 [masterKeyBytes] for `lscp1$` secrets).
     */
    fun importBytes(
        bytes: ByteArray?,
        password: String? = null,
        masterKeyBytes: ByteArray? = null
    ): ArrayList<Entry> {
        require(bytes != null && bytes.isNotEmpty()) { "LinSCP import file is empty" }
        require(bytes.size <= LinScpCredentials.MAX_FILE_BYTES) { "LinSCP import exceeds 16 MiB" }
        if (isEncryptedVault(bytes)) {
            val requiredPassword = password ?: throw IllegalArgumentException("LinSCP backup password required")
            return openVault(bytes, requiredPassword)
        }
        val text = LinScpText.decodeUtf8Strict(bytes, "LinSCP import file is not valid UTF-8")
            .trimStart('\uFEFF')
        val trimmed = text.trim()
        require(trimmed.isNotEmpty()) { "LinSCP import file is empty" }
        val callerKey = if (masterKeyBytes != null && masterKeyBytes.isNotEmpty()) {
            LinScp1Codec.parseMasterKey(masterKeyBytes)
        } else null
        try {
            if (trimmed.startsWith("[")) {
                // Android's org.json accepts bare INI section names as JSON strings, so do
                // not use a lenient parser to distinguish the two formats. Credential arrays
                // start with an object (or an empty-array terminator, rejected by validation).
                // A real INI can use a numeric/quoted section name as well.
                if (LinScpIni.looksLikeSessionsIni(trimmed) && trimmed.lineSequence().any {
                        val line = it.trim(); !line.startsWith("[") && !line.startsWith("#") && !line.startsWith(";") && '=' in line
                    }) return LinScpIni.importSessionsIni(trimmed, callerKey)
                val next = trimmed.drop(1).trimStart()
                val jsonToken = next.firstOrNull()?.let { it in "{]\"[0123456789-" } == true ||
                    listOf("null", "true", "false").any { next.startsWith(it + "]") || next.startsWith(it + ",") }
                if (jsonToken || !LinScpIni.looksLikeSessionsIni(trimmed)) {
                    return importPlainDocument(trimmed)
                }
            }
            if (trimmed.startsWith("{")) {
                return LinScpIni.importBackupBundleJson(trimmed, callerKey)
            }
            require(LinScpIni.looksLikeSessionsIni(trimmed)) { "Unsupported LinSCP file format" }
            return LinScpIni.importSessionsIni(trimmed, callerKey)
        } finally {
            callerKey?.fill(0)
        }
    }

    /**
     * Opens a LinSCP `LSCPVLT2` encrypted credential vault and returns its serialized
     * [VaultJson] string (used so [EncryptedBackupCodec.open] can also restore LinSCP `.json.aes`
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
     * Decrypts and validates a LinSCP `LSCPVLT2` encrypted credential vault, enriching paired
     * `SSH_KEY` entries with their session/jump-host login password and connection host so both
     * the SSH Keys tab and the Passwords tab carry complete, usable credentials.
     */
    fun openVault(bytes: ByteArray, password: String): ArrayList<Entry> {
        require(com.fairuniversal.offlineotp.domain.CredentialDocumentCodec().encryptedLinScp(bytes.take(8).toByteArray(), bytes.size)) { "Invalid LinSCP vault framing" }
        require(bytes.size <= LinScpCredentials.MAX_FILE_BYTES) { "The LinSCP credential vault exceeds 16 MiB" }
        require(isEncryptedVault(bytes)) { "Unsupported LinSCP credential-vault format or version" }
        require(password.isNotEmpty() && password.length <= InputPolicy.MAX_TEXT_CHARS) {
            "Backup password must contain 1 to 1024 characters"
        }

        val salt = bytes.copyOfRange(FILE_MAGIC.size, FILE_MAGIC.size + LinScpCredentials.SALT_BYTES)
        val nonceStart = FILE_MAGIC.size + LinScpCredentials.SALT_BYTES
        val ciphertextStart = nonceStart + LinScpCredentials.NONCE_BYTES
        val nonce = bytes.copyOfRange(nonceStart, ciphertextStart)
        val ciphertext = bytes.copyOfRange(ciphertextStart, bytes.size)

        val keyBytes = Argon2id.deriveFromPassword(
            password = password,
            salt = salt,
            memoryKiB = LinScpCredentials.ARGON2_MEMORY_KIB,
            iterations = LinScpCredentials.ARGON2_ITERATIONS,
            parallelism = LinScpCredentials.ARGON2_PARALLELISM,
            tagLength = Constants.ARGON2_HASH_LENGTH
        )
        var plaintext: ByteArray? = null
        try {
            val secretKey = SecretKeySpec(keyBytes, "AES")
            plaintext = CryptoPrimitives.decryptWithAad(secretKey, nonce, ciphertext, FILE_MAGIC)
            val jsonText = LinScpText.decodeUtf8Strict(plaintext, "Invalid LinSCP credential-vault UTF-8")
            return importPlainDocument(jsonText)
        } finally {
            keyBytes.fill(0)
            plaintext?.fill(0)
        }
    }

    /**
     * Encrypts all `SSH_KEY` and `PASSWORD` entries from [entries] in LinSCP's `LSCPVLT2`
     * Argon2id + AES-256-GCM interchange format, ready for `Options → Credential vault → Import`
     * in LinSCP.
     */
    fun exportVault(
        entries: List<Entry>,
        password: String,
        salt: ByteArray = CryptoPrimitives.generateRandom(LinScpCredentials.SALT_BYTES),
        nonce: ByteArray = CryptoPrimitives.generateRandom(LinScpCredentials.NONCE_BYTES)
    ): ByteArray {
        require(password.isNotEmpty() && password.length <= InputPolicy.MAX_TEXT_CHARS) {
            "Backup password must contain 1 to 1024 characters"
        }
        require(salt.size == LinScpCredentials.SALT_BYTES) { "LinSCP salt must be $LinScpCredentials.SALT_BYTES bytes" }
        require(nonce.size == LinScpCredentials.NONCE_BYTES) { "LinSCP nonce must be $LinScpCredentials.NONCE_BYTES bytes" }

        val plainBytes = exportPlain(entries)
        val keyBytes = Argon2id.deriveFromPassword(
            password = password,
            salt = salt,
            memoryKiB = LinScpCredentials.ARGON2_MEMORY_KIB,
            iterations = LinScpCredentials.ARGON2_ITERATIONS,
            parallelism = LinScpCredentials.ARGON2_PARALLELISM,
            tagLength = Constants.ARGON2_HASH_LENGTH
        )
        try {
            require(plainBytes.size <= LinScpCredentials.MAX_FILE_BYTES) { "The credential vault exceeds 16 MiB" }
            val secretKey = SecretKeySpec(keyBytes, "AES")
            val ciphertext = CryptoPrimitives.encryptWithAad(secretKey, nonce, plainBytes, FILE_MAGIC)
            val total = FILE_MAGIC.size.toLong() + LinScpCredentials.SALT_BYTES + LinScpCredentials.NONCE_BYTES + ciphertext.size
            require(total <= LinScpCredentials.MAX_FILE_BYTES) { "The encrypted vault exceeds 16 MiB" }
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

        val linkedKeyLabels = HashSet<String>()
        for (entry in credentials) {
            if (entry.isPassword()) {
                val fields = entry.getPasswordFields()
                val mainKey = fields.value(LinScpCredentials.SSH_KEY_LABEL_COLUMN).trim()
                val tunnelKey = fields.value(LinScpCredentials.TUNNEL_KEY_LABEL_COLUMN).trim()
                if (mainKey.isNotEmpty()) linkedKeyLabels.add(mainKey)
                if (tunnelKey.isNotEmpty()) linkedKeyLabels.add(tunnelKey)
            }
        }

        val encodedArray = JSONArray()
        val usedKeyLabels = HashSet<String>()
        for (entry in credentials) {
            if (entry.isSshKey()) {
                encodedArray.put(LinScpRows.encodeSshEntryForLinScp(entry, linkedKeyLabels, usedKeyLabels))
            } else if (entry.isPassword()) {
                encodedArray.put(LinScpRows.encodePasswordEntryForLinScp(entry))
            }
        }

        val plainBytes = encodedArray.toString().toByteArray(StandardCharsets.UTF_8)
        if (plainBytes.size > LinScpCredentials.MAX_FILE_BYTES) { plainBytes.fill(0); throw IllegalArgumentException("LinSCP document exceeds 16 MiB") }
        return plainBytes
    }

    private fun importPlainDocument(text: String): ArrayList<Entry> {
        require(com.fairuniversal.offlineotp.domain.CredentialDocumentCodec().linScp(text, false) != null) { "Invalid LinSCP credential document" }
        InputPolicy.jsonDepth(text)
        require(text.trimStart().startsWith("[")) { "Credential document must be a JSON array" }
        val array = JSONArray(text)
        require(array.length() in 1..InputPolicy.MAX_ENTRIES)
        return LinScpRows.parseVaultEntries(array)
    }
}
