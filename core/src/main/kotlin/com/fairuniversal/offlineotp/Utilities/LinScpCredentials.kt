package com.fairuniversal.offlineotp.Utilities

import org.json.JSONException
import org.json.JSONObject
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.domain.LinScpInterchangeCodec
import java.security.GeneralSecurityException
import java.util.Locale

/**
 * Portable credential interchange with LinSCP (`https://github.com/unsubstantiation/LinSCP`).
 *
 * Supports:
 * 1. **LinSCP v2 encrypted credential-vault interchange (`LSCPVLT2`)**:
 *    `[8-byte ASCII "LSCPVLT2"][16-byte Argon2id salt][12-byte GCM nonce][AES-256-GCM ct + 16-byte tag]`
 *    keyed by Argon2id v1.3 (`65,536 KiB` memory, `3` iterations, `1` lane, 256-bit key) with
 *    `"LSCPVLT2"` authenticated as GCM associated data, carrying both `SSH_KEY` and `PASSWORD`
 *    entries (with `linscp_session_json`, `linscp_ssh_key_label`, `linscp_tunnel_key_label`).
 *    Supports both importing from and exporting back to LinSCP (`Options → Credential vault`).
 * 2. **LinSCP portable `BackupBundle` JSON (`version = 1`)**:
 *    Decrypts `lscp1$` saved-session passwords using `sessions_key_b64` (or an explicit 32-byte
 *    `sessions.key`) and imports saved SSH/SFTP/SCP/FTP/WebDAV/S3/remote-desktop sessions.
 * 3. **LinSCP `sessions.ini`**:
 *    Parses `[SiteName]` sections directly (plaintext or decrypted with an accompanying 32-byte
 *    `sessions.key`).
 *
 * This object is the public surface. The implementation is split by responsibility into
 * [LinScpVault] (the `LSCPVLT2` container and the credential-document round trip),
 * [LinScpIni] (`BackupBundle`/`sessions.ini` ingest and the session-JSON/URL rules),
 * [LinScpRows] (row encode/decode and validation), [LinScp1Codec] (the `lscp1$` password blob)
 * and [LinScpText] (stateless UTF-8/JSON helpers). Call sites keep using this object; the
 * constant columns and the `@JvmStatic` entry points are the stable API.
 */
object LinScpCredentials {
    const val FILE_MAGIC_TEXT = "LSCPVLT2"

    const val ARGON2_MEMORY_KIB = 64 * 1024
    const val ARGON2_ITERATIONS = 3
    const val ARGON2_PARALLELISM = 1
    const val SALT_BYTES = 16
    const val NONCE_BYTES = 12
    const val GCM_TAG_BYTES = 16
    const val MIN_VAULT_BYTES = 8 + SALT_BYTES + NONCE_BYTES + GCM_TAG_BYTES
    const val MAX_FILE_BYTES = BoundedInputReader.MAX_DOCUMENT_BYTES

    const val SESSION_JSON_COLUMN = "linscp_session_json"
    const val SSH_KEY_LABEL_COLUMN = "linscp_ssh_key_label"
    const val TUNNEL_KEY_LABEL_COLUMN = "linscp_tunnel_key_label"

    const val LSCP1_PREFIX = "lscp1$"
    const val MASTER_KEY_BYTES = 32

    /** True when [bytes] starts with the 8-byte `"LSCPVLT2"` encrypted credential-vault marker. */
    @JvmStatic
    fun isEncryptedVault(bytes: ByteArray?): Boolean = LinScpVault.isEncryptedVault(bytes)

    /**
     * True when [bytes] is a plaintext `sessions.ini` (or a `BackupBundle` JSON missing
     * `sessions_key_b64`) that contains `lscp1$` encrypted passwords requiring `sessions.key`.
     */
    @JvmStatic
    fun needsSessionMasterKey(bytes: ByteArray?): Boolean = LinScpVault.needsSessionMasterKey(bytes)

    /**
     * Imports an `LSCPVLT2` vault, a `BackupBundle` JSON or a `sessions.ini` into entries.
     *
     * @param password the vault password for `LSCPVLT2`/encrypted-tunnel content
     * @param masterKeyBytes an explicit 32-byte `sessions.key` for `lscp1$` secrets; used when
     *   the document does not carry `sessions_key_b64`
     */
    @JvmStatic
    @JvmOverloads
    @Throws(GeneralSecurityException::class)
    fun importBytes(
        bytes: ByteArray?,
        password: String? = null,
        masterKeyBytes: ByteArray? = null
    ): ArrayList<Entry> = LinScpVault.importBytes(bytes, password, masterKeyBytes)

    /**
     * Opens a LinSCP `LSCPVLT2` encrypted credential vault and returns its serialized
     * `VaultJson` string (used so [EncryptedBackupCodec.open] can also restore LinSCP `.json.aes`
     * exports seamlessly).
     */
    @JvmStatic
    @Throws(GeneralSecurityException::class)
    fun openVaultToJson(bytes: ByteArray, password: String): String = LinScpVault.openVaultToJson(bytes, password)

    /**
     * Decrypts and validates a LinSCP `LSCPVLT2` encrypted credential vault, enriching paired
     * `SSH_KEY` entries with their session/jump-host login password and connection host so both
     * the SSH Keys tab and the Passwords tab carry complete, usable credentials.
     */
    @JvmStatic
    @Throws(GeneralSecurityException::class)
    fun openVault(bytes: ByteArray, password: String): ArrayList<Entry> = LinScpVault.openVault(bytes, password)

    /**
     * Encrypts all `SSH_KEY` and `PASSWORD` entries from [entries] in LinSCP's `LSCPVLT2`
     * Argon2id + AES-256-GCM interchange format, ready for `Options → Credential vault → Import`
     * in LinSCP.
     */
    @JvmStatic
    @JvmOverloads
    @Throws(GeneralSecurityException::class)
    fun exportVault(
        entries: List<Entry>,
        password: String,
        salt: ByteArray = CryptoPrimitives.generateRandom(SALT_BYTES),
        nonce: ByteArray = CryptoPrimitives.generateRandom(NONCE_BYTES)
    ): ByteArray = LinScpVault.exportVault(entries, password, salt, nonce)

    /** Explicit unencrypted export. Callers must obtain informed opt-in; never infer from a blank password. */
    @JvmStatic
    fun exportPlain(entries: List<Entry>): ByteArray = LinScpVault.exportPlain(entries)

    /**
     * UTC timestamped filename matching LinSCP's `offlineotp_vault::timestamped_filename`.
     *
     * The rule is `LinScpInterchangeCodec.sessionFilename`'s, not a second copy of it: the iPhone
     * asks the same object, so the phone and the iPhone cannot disagree about the name of a file one
     * writes and the other opens. This delegates rather than restating, and the `java.text` format
     * string that used to sit here went with the copy.
     */
    @JvmStatic
    @JvmOverloads
    fun exportFilename(epochMillis: Long = System.currentTimeMillis(), plainText: Boolean = false): String =
        LinScpInterchangeCodec.sessionFilename(epochMillis, plainText)

    /**
     * Formats a `PASSWORD` entry's fields for the Android/desktop details dialog, expanding
     * `linscp_session_json` into readable connection lines while keeping ordinary columns intact.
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
            addLine("Protocol", LinScpText.nonNullString(site, "protocol"))
            val host = LinScpText.nonNullString(site, "host")
            val port = site.optInt("port", 0)
            if (host.isNotEmpty()) {
                addLine("Host", if (port > 0) "$host:$port" else host)
            }
            addLine("Remote directory", LinScpText.nonNullString(site, "remote_directory"))
            addLine("Host key", LinScpText.nonNullString(site, "hostkey"))
            addLine("Preset", LinScpText.nonNullString(site, "preset"))
            val sshKeyLabel = fields.value(SSH_KEY_LABEL_COLUMN)
            addLine("SSH key entry", sshKeyLabel)
            val tunnelObj = site.opt("tunnel") as? JSONObject
            if (tunnelObj != null && (tunnelObj.optBoolean("enabled", false) ||
                        LinScpText.nonNullString(tunnelObj, "host").isNotEmpty())) {
                val tHost = LinScpText.nonNullString(tunnelObj, "host")
                val tPort = tunnelObj.optInt("port", 22)
                val tUser = LinScpText.nonNullString(tunnelObj, "username")
                val target = if (tPort > 0) "$tHost:$tPort" else tHost
                addLine("Jump host", if (tUser.isNotEmpty()) "$tUser@$target" else target)
                addLine("Jump-host password", LinScpText.nonNullString(tunnelObj, "password"))
                addLine("Jump-host key entry", fields.value(TUNNEL_KEY_LABEL_COLUMN))
            }
            val proxyMethod = LinScpText.nonNullString(site, "proxy_method")
            val proxyHost = LinScpText.nonNullString(site, "proxy_host")
            if (proxyHost.isNotEmpty() && !proxyMethod.equals("none", ignoreCase = true) && proxyMethod != "0") {
                val proxyPort = site.optInt("proxy_port", 0)
                addLine("Proxy", "$proxyMethod ${if (proxyPort > 0) "$proxyHost:$proxyPort" else proxyHost}".trim())
                addLine("Proxy username", LinScpText.nonNullString(site, "proxy_username"))
                addLine("Proxy password", LinScpText.nonNullString(site, "proxy_password"))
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
     * Parses a 32-byte LinSCP `sessions.key` (raw 32 bytes or standard Base64 with optional
     * surrounding ASCII whitespace).
     */
    @JvmStatic
    fun parseMasterKey(content: ByteArray): ByteArray = LinScp1Codec.parseMasterKey(content)

    /**
     * Decrypts and authenticates a LinSCP `lscp1$` saved-session password token using the 32-byte
     * `sessions.key` master key.
     */
    @JvmStatic
    fun decryptLscp1Password(encoded: String, masterKey: ByteArray): String =
        LinScp1Codec.decryptLscp1Password(encoded, masterKey)
}
