package com.fairuniversal.offlineotp.Utilities

import org.json.JSONException
import org.json.JSONObject
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.domain.SshBossInterchangeCodec
import java.security.GeneralSecurityException
import java.util.Locale

/**
 * Portable credential interchange with SSHBoss (`https://github.com/unsubstantiation/SSHBoss`).
 *
 * Supports:
 * 1. **SSHBoss v2 encrypted credential-vault interchange (`SSHBVLT2`)**:
 *    `[8-byte ASCII "SSHBVLT2"][16-byte Argon2id salt][12-byte GCM nonce][AES-256-GCM ct + 16-byte tag]`
 *    keyed by Argon2id v1.3 (`65,536 KiB` memory, `3` iterations, `1` lane, 256-bit key) with
 *    `"SSHBVLT2"` authenticated as GCM associated data, carrying both `SSH_KEY` and `PASSWORD`
 *    entries (with `sshboss_session_json`, `sshboss_ssh_key_label`, `sshboss_tunnel_key_label`).
 *    Supports both importing from and exporting back to SSHBoss (`Options → Credential vault`).
 * 2. **SSHBoss portable `BackupBundle` JSON (`version = 1`)**:
 *    Decrypts `sshboss1$` saved-session passwords using `sessions_key_b64` (or an explicit 32-byte
 *    `sessions.key`) and imports saved SSH/SFTP/SCP/FTP/WebDAV/S3/remote-desktop sessions.
 * 3. **SSHBoss `sessions.ini`**:
 *    Parses `[SiteName]` sections directly (plaintext or decrypted with an accompanying 32-byte
 *    `sessions.key`).
 *
 * This object is the public surface. The implementation is split by responsibility into
 * [SshBossVault] (the `SSHBVLT2` container and the credential-document round trip),
 * [SshBossIni] (`BackupBundle`/`sessions.ini` ingest and the session-JSON/URL rules),
 * shared [SshBossInterchangeCodec] (record interpretation), [SshBoss1Codec] (the `sshboss1$` password blob)
 * and [SshBossText] (stateless UTF-8/JSON helpers). Call sites keep using this object; the
 * constant columns and the `@JvmStatic` entry points are the stable API.
 */
object SshBossCredentials {
    const val FILE_MAGIC_TEXT = "SSHBVLT2"

    const val ARGON2_MEMORY_KIB = 64 * 1024
    const val ARGON2_ITERATIONS = 3
    const val ARGON2_PARALLELISM = 1
    const val SALT_BYTES = 16
    const val NONCE_BYTES = 12
    const val GCM_TAG_BYTES = 16
    const val MIN_VAULT_BYTES = 8 + SALT_BYTES + NONCE_BYTES + GCM_TAG_BYTES
    const val MAX_FILE_BYTES = BoundedInputReader.MAX_DOCUMENT_BYTES

    const val SESSION_JSON_COLUMN = "sshboss_session_json"
    const val SSH_KEY_LABEL_COLUMN = "sshboss_ssh_key_label"
    const val TUNNEL_KEY_LABEL_COLUMN = "sshboss_tunnel_key_label"

    const val SSHBOSS1_PREFIX = "sshboss1$"
    const val MASTER_KEY_BYTES = 32

    /** True when [bytes] starts with the 8-byte `"SSHBVLT2"` encrypted credential-vault marker. */
    @JvmStatic
    fun isEncryptedVault(bytes: ByteArray?): Boolean = SshBossVault.isEncryptedVault(bytes)

    /**
     * True when [bytes] is a plaintext `sessions.ini` (or a `BackupBundle` JSON missing
     * `sessions_key_b64`) that contains `sshboss1$` encrypted passwords requiring `sessions.key`.
     */
    @JvmStatic
    fun needsSessionMasterKey(bytes: ByteArray?): Boolean = SshBossVault.needsSessionMasterKey(bytes)

    /**
     * Imports an `SSHBVLT2` vault, a `BackupBundle` JSON or a `sessions.ini` into entries.
     *
     * @param password the vault password for `SSHBVLT2`/encrypted-tunnel content
     * @param masterKeyBytes an explicit 32-byte `sessions.key` for `sshboss1$` secrets; used when
     *   the document does not carry `sessions_key_b64`
     */
    @JvmStatic
    @JvmOverloads
    @Throws(GeneralSecurityException::class)
    fun importBytes(
        bytes: ByteArray?,
        password: String? = null,
        masterKeyBytes: ByteArray? = null
    ): ArrayList<Entry> = SshBossVault.importBytes(bytes, password, masterKeyBytes)

    /**
     * Opens a SSHBoss `SSHBVLT2` encrypted credential vault and returns its serialized
     * `VaultJson` string (used so [EncryptedBackupCodec.open] can also restore SSHBoss `.json.aes`
     * exports seamlessly).
     */
    @JvmStatic
    @Throws(GeneralSecurityException::class)
    fun openVaultToJson(bytes: ByteArray, password: String): String = SshBossVault.openVaultToJson(bytes, password)

    /**
     * Decrypts and validates a SSHBoss `SSHBVLT2` encrypted credential vault, enriching paired
     * `SSH_KEY` entries with their session/jump-host login password and connection host so both
     * the SSH Keys tab and the Passwords tab carry complete, usable credentials.
     */
    @JvmStatic
    @Throws(GeneralSecurityException::class)
    fun openVault(bytes: ByteArray, password: String): ArrayList<Entry> = SshBossVault.openVault(bytes, password)

    /**
     * Encrypts all `SSH_KEY` and `PASSWORD` entries from [entries] in SSHBoss's `SSHBVLT2`
     * Argon2id + AES-256-GCM interchange format, ready for `Options → Credential vault → Import`
     * in SSHBoss.
     */
    @JvmStatic
    @JvmOverloads
    @Throws(GeneralSecurityException::class)
    fun exportVault(
        entries: List<Entry>,
        password: String,
        salt: ByteArray = CryptoPrimitives.generateRandom(SALT_BYTES),
        nonce: ByteArray = CryptoPrimitives.generateRandom(NONCE_BYTES)
    ): ByteArray = SshBossVault.exportVault(entries, password, salt, nonce)

    /** Explicit unencrypted export. Callers must obtain informed opt-in; never infer from a blank password. */
    @JvmStatic
    fun exportPlain(entries: List<Entry>): ByteArray = SshBossVault.exportPlain(entries)

    /**
     * UTC timestamped filename matching SSHBoss's `offlineotp_vault::timestamped_filename`.
     *
     * The rule is `SshBossInterchangeCodec.sessionFilename`'s, not a second copy of it: the iPhone
     * asks the same object, so the phone and the iPhone cannot disagree about the name of a file one
     * writes and the other opens. This delegates rather than restating, and the `java.text` format
     * string that used to sit here went with the copy.
     */
    @JvmStatic
    @JvmOverloads
    fun exportFilename(epochMillis: Long = System.currentTimeMillis(), plainText: Boolean = false): String =
        SshBossInterchangeCodec.sessionFilename(epochMillis, plainText)

    /**
     * Formats a `PASSWORD` entry's fields for the Android/desktop details dialog, expanding
     * `sshboss_session_json` into readable connection lines while keeping ordinary columns intact.
     */
    @JvmStatic
    fun formatPasswordDetails(fields: PasswordMaterial.Fields): String {
        val sessionJson = fields.value(SESSION_JSON_COLUMN)
        if (sessionJson.isBlank()) {
            val cols = fields.columns()
            return cols.indices.joinToString("\n\n") { "${cols[it]}: ${fields.valueAt(it)}" }
        }
        val lines = ArrayList<String>()
        fun addLine(label: String, value: String) {
            if (value.isNotEmpty()) lines.add("$label: $value")
        }
        addLine("URL", fields.value("url"))
        addLine("Username", fields.value("username"))
        addLine("Password", fields.value("password"))
        try {
            val site = JSONObject(sessionJson)
            addLine("Protocol", SshBossText.nonNullString(site, "protocol"))
            val host = SshBossText.nonNullString(site, "host")
            val port = site.optInt("port", 0)
            if (host.isNotEmpty()) {
                addLine("Host", if (port > 0) "$host:$port" else host)
            }
            addLine("Remote directory", SshBossText.nonNullString(site, "remote_directory"))
            addLine("Host key", SshBossText.nonNullString(site, "hostkey"))
            addLine("Preset", SshBossText.nonNullString(site, "preset"))
            val sshKeyLabel = fields.value(SSH_KEY_LABEL_COLUMN)
            addLine("SSH key entry", sshKeyLabel)
            val tunnelObj = site.opt("tunnel") as? JSONObject
            if (tunnelObj != null && (tunnelObj.optBoolean("enabled", false) ||
                        SshBossText.nonNullString(tunnelObj, "host").isNotEmpty())) {
                val tHost = SshBossText.nonNullString(tunnelObj, "host")
                val tPort = tunnelObj.optInt("port", 22)
                val tUser = SshBossText.nonNullString(tunnelObj, "username")
                val target = if (tPort > 0) "$tHost:$tPort" else tHost
                addLine("Jump host", if (tUser.isNotEmpty()) "$tUser@$target" else target)
                addLine("Jump-host password", SshBossText.nonNullString(tunnelObj, "password"))
                addLine("Jump-host key entry", fields.value(TUNNEL_KEY_LABEL_COLUMN))
            }
            val proxyMethod = SshBossText.nonNullString(site, "proxy_method")
            val proxyHost = SshBossText.nonNullString(site, "proxy_host")
            if (proxyHost.isNotEmpty() && !proxyMethod.equals("none", ignoreCase = true) && proxyMethod != "0") {
                val proxyPort = site.optInt("proxy_port", 0)
                addLine("Proxy", "$proxyMethod ${if (proxyPort > 0) "$proxyHost:$proxyPort" else proxyHost}".trim())
                addLine("Proxy username", SshBossText.nonNullString(site, "proxy_username"))
                addLine("Proxy password", SshBossText.nonNullString(site, "proxy_password"))
            }
        } catch (_: JSONException) {
            addLine(SESSION_JSON_COLUMN, sessionJson)
        }
        for (col in fields.columns()) {
            val normalized = col.trim().lowercase(Locale.ROOT)
            if (normalized !in setOf(
                    "url", "username", "password",
                    SESSION_JSON_COLUMN, SSH_KEY_LABEL_COLUMN, TUNNEL_KEY_LABEL_COLUMN
                )) {
                addLine(col, fields.value(col))
            }
        }
        return lines.joinToString("\n\n")
    }

    /**
     * Parses a 32-byte SSHBoss `sessions.key` (raw 32 bytes or standard Base64 with optional
     * surrounding ASCII whitespace).
     */
    @JvmStatic
    fun parseMasterKey(content: ByteArray): ByteArray = SshBoss1Codec.parseMasterKey(content)

    /**
     * Decrypts and authenticates a SSHBoss `sshboss1$` saved-session password token using the 32-byte
     * `sessions.key` master key.
     */
    @JvmStatic
    fun decryptSshBoss1Password(encoded: String, masterKey: ByteArray): String =
        SshBoss1Codec.decryptSshBoss1Password(encoded, masterKey)
}
