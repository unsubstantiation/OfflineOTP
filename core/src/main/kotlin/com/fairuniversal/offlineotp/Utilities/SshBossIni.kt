package com.fairuniversal.offlineotp.Utilities

import org.json.JSONException
import org.json.JSONObject
import com.fairuniversal.offlineotp.Database.Entry
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * SSHBoss portable `BackupBundle` JSON and `sessions.ini` ingest: saved-session parsing (with
 * `sshboss1$` passwords decrypted through [SshBoss1Codec]), the session export JSON, the session
 * URL rule, and the INI toggle/protocol vocabulary. `local_directory` and other secret-bearing
 * extras are consumed here and never re-emitted.
 */
internal object SshBossIni {

    private val SENSITIVE_EXTRA_KEYS = setOf(
        "s3_secret_key",
        "s3_session_token",
        "password",
        "proxy_password",
        "tunnel_password",
        "tunnel_passphrase",
        "tls_key_passphrase"
    )
    private val LOCAL_PATH_EXTRA_KEYS = setOf(
        "tls_certificate_file",
        "tls_private_key_file",
        "tls_ca_file",
        "private_key",
        "tunnel_private_key",
        "local_directory"
    )


    fun importBackupBundleJson(jsonText: String, callerMasterKey: ByteArray?): ArrayList<Entry> {
        require(com.fairuniversal.offlineotp.domain.CredentialDocumentCodec().sshBoss(jsonText, true) != null) { "Invalid SSHBoss bundle" }
        InputPolicy.jsonDepth(jsonText)
        val bundle = try {
            JSONObject(jsonText)
        } catch (error: JSONException) {
            throw IllegalArgumentException("Invalid SSHBoss backup JSON", error)
        }
        if (bundle.has("version")) {
            val version = bundle.optInt("version", -1)
            require(version == 1) { "Unsupported SSHBoss backup bundle version: $version" }
        }
        require(bundle.has("sessions_ini")) { "JSON is not a SSHBoss BackupBundle" }
        val iniText = SshBossText.nonNullString(bundle, "sessions_ini")
        require(iniText.isNotBlank()) { "SSHBoss backup contains no saved sessions" }

        val keyB64 = SshBossText.nonNullString(bundle, "sessions_key_b64").trim()
        val bundleKey = if (keyB64.isNotEmpty()) {
            SshBoss1Codec.parseMasterKey(keyB64.toByteArray(StandardCharsets.US_ASCII))
        } else {
            callerMasterKey?.copyOf()
        }
        return try {
            importSessionsIni(iniText, bundleKey)
        } finally {
            bundleKey?.fill(0)
        }
    }

    fun importSessionsIni(iniText: String, masterKey: ByteArray?): ArrayList<Entry> {
        val sites = parseSessionsIni(iniText, masterKey)
        require(sites.isNotEmpty()) { "No saved sessions found in SSHBoss configuration" }
        require(sites.size <= InputPolicy.MAX_ENTRIES) {
            "SSHBoss import exceeds ${InputPolicy.MAX_ENTRIES} sessions"
        }

        val entries = ArrayList<Entry>(sites.size)
        try {
            var totalBytes = 0L
            for (site in sites) {
                validateSessionForExport(site)
                val exportedPassword = site.password?.takeIf { it.isNotEmpty() }
                    ?: site.extraFields["s3_secret_key"].orEmpty()
                val exportedUsername = site.username.ifEmpty {
                    site.extraFields["s3_access_key"].orEmpty()
                }
                val sessionJson = buildPortableSessionJson(site, exportedUsername, exportedPassword)
                val url = buildSessionUrl(site.protocol, site.host, site.port)
                val fields = listOf(
                    "url" to url,
                    "username" to exportedUsername,
                    "password" to exportedPassword,
                    SshBossCredentials.SESSION_JSON_COLUMN to sessionJson
                )
                val issuer = site.host.ifBlank { "SSHBoss" }
                val entry = Entry.passwordFields(site.name, issuer, fields)
                entries.add(entry)
                totalBytes += entry.getSecretSize()
                require(totalBytes <= PasswordImport.MAX_BATCH_PAYLOAD_BYTES) {
                    "SSHBoss import exceeds vault batch size limit"
                }
            }
            return entries
        } catch (error: RuntimeException) {
            entries.forEach { it.destroy() }
            throw error
        }
    }

    private class ParsedIniSite(
        val name: String,
        val protocol: String,
        val host: String,
        val port: Int,
        val username: String,
        val password: String?,
        val hostkey: String?,
        val remoteDirectory: String,
        val preset: String,
        val lastUsed: Long?,
        val proxyMethod: String,
        val proxyHost: String,
        val proxyPort: Int,
        val proxyUsername: String,
        val proxyPassword: String?,
        val proxyCommand: String,
        val proxyExclude: String,
        val proxyDns: String,
        val proxyLocalhost: Boolean,
        val tunnelEnabled: Boolean,
        val tunnelHost: String,
        val tunnelPort: Int,
        val tunnelUsername: String,
        val tunnelPassword: String?,
        val tunnelPassphrase: String?,
        val tunnelHostkey: String,
        val tunnelLocalPort: Int,
        val extraFields: Map<String, String>
    )

    private fun parseSessionsIni(iniText: String, masterKey: ByteArray?): List<ParsedIniSite> {
        val byName = LinkedHashMap<String, ParsedIniSite>()
        var currentSection: String? = null
        val currentFields = LinkedHashMap<String, String>()

        fun flushSection() {
            val sectionName = currentSection?.trim()?.takeIf { it.isNotEmpty() }
            if (sectionName == null) {
                currentFields.clear()
                return
            }
            val map = LinkedHashMap(currentFields)
            currentFields.clear()

            val protocol = normalizeProtocol(map.remove("protocol"))
            val host = map.remove("host").orEmpty()
            val port = map.remove("port")?.trim()?.toIntOrNull()?.takeIf { it in 1..65535 }
                ?: defaultPortForProtocol(protocol)
            val username = map.remove("username").orEmpty()
            val password = decodeIniSecret(map.remove("password"), masterKey, sectionName, "password")
            map.remove("private_key")
            val hostkey = map.remove("hostkey")?.takeIf { it.isNotEmpty() }
            val remoteDirectory = map.remove("remote_directory").orEmpty()
            map.remove("local_directory")
            val preset = map.remove("preset").orEmpty()
            val lastUsed = map.remove("last_used")?.trim()?.toLongOrNull()?.takeIf { it >= 0L }

            val proxyMethod = map.remove("proxy_method").orEmpty()
            val proxyHost = map.remove("proxy_host").orEmpty()
            val proxyPort = map.remove("proxy_port")?.trim()?.toIntOrNull()?.takeIf { it in 1..65535 } ?: 0
            val proxyUsername = map.remove("proxy_username").orEmpty()
            val proxyPassword = decodeIniSecret(map.remove("proxy_password"), masterKey, sectionName, "proxy_password")
            val proxyCommand = map.remove("proxy_command").orEmpty()
            val proxyExclude = map.remove("proxy_exclude").orEmpty()
            val proxyDns = map.remove("proxy_dns").orEmpty()
            val proxyLocalhost = parseToggleIni(map.remove("proxy_localhost")) ?: false

            val tunnelEnabled = parseToggleIni(map.remove("tunnel")) ?: false
            val tunnelHost = map.remove("tunnel_host").orEmpty()
            val tunnelPort = map.remove("tunnel_port")?.trim()?.toIntOrNull()?.takeIf { it in 1..65535 } ?: 22
            val tunnelUsername = map.remove("tunnel_username").orEmpty()
            val tunnelPassword = decodeIniSecret(map.remove("tunnel_password"), masterKey, sectionName, "tunnel_password")
            map.remove("tunnel_private_key")
            val tunnelPassphrase = decodeIniSecret(map.remove("tunnel_passphrase"), masterKey, sectionName, "tunnel_passphrase")
            val tunnelHostkey = map.remove("tunnel_hostkey").orEmpty()
            val tunnelLocalPort = map.remove("tunnel_local_port")?.trim()?.toIntOrNull()?.takeIf { it in 0..65535 } ?: 0

            byName[sectionName] = ParsedIniSite(
                name = sectionName,
                protocol = protocol,
                host = host,
                port = port,
                username = username,
                password = password,
                hostkey = hostkey,
                remoteDirectory = remoteDirectory,
                preset = preset,
                lastUsed = lastUsed,
                proxyMethod = proxyMethod,
                proxyHost = proxyHost,
                proxyPort = proxyPort,
                proxyUsername = proxyUsername,
                proxyPassword = proxyPassword,
                proxyCommand = proxyCommand,
                proxyExclude = proxyExclude,
                proxyDns = proxyDns,
                proxyLocalhost = proxyLocalhost,
                tunnelEnabled = tunnelEnabled,
                tunnelHost = tunnelHost,
                tunnelPort = tunnelPort,
                tunnelUsername = tunnelUsername,
                tunnelPassword = tunnelPassword,
                tunnelPassphrase = tunnelPassphrase,
                tunnelHostkey = tunnelHostkey,
                tunnelLocalPort = tunnelLocalPort,
                extraFields = LinkedHashMap(map)
            )
        }

        val sections = requireNotNull(com.fairuniversal.offlineotp.domain.SshBossSessionCodec().parse(iniText)) { "Malformed SSHBoss sessions.ini" }
        for (section in sections) {
            currentSection = section.name
            currentFields.putAll(section.fields)
            flushSection()
        }
        return ArrayList(byName.values)
    }

    private fun decodeIniSecret(
        raw: String?,
        masterKey: ByteArray?,
        sectionName: String,
        fieldName: String
    ): String? {
        if (raw.isNullOrEmpty()) return null
        if (!raw.startsWith(SshBossCredentials.SSHBOSS1_PREFIX)) return raw
        val key = masterKey ?: throw IllegalArgumentException(
            "Session '$sectionName' has an encrypted $fieldName requiring SSHBoss's sessions.key"
        )
        return SshBoss1Codec.decryptSshBoss1Password(raw, key)
    }

    private fun validateSessionForExport(site: ParsedIniSite) {
        require(site.name.trim().isNotEmpty() && site.name.length <= InputPolicy.MAX_TEXT_CHARS &&
                !site.name.contains(']') && site.name.none { it.isISOControl() }) {
            "Saved session '${site.name}' has an invalid name"
        }
        require(site.extraFields["s3_session_token"].isNullOrEmpty()) {
            "Session '${site.name}' contains an ephemeral S3 session token"
        }
        for ((key, value) in site.extraFields) {
            val lower = key.lowercase(Locale.ROOT)
            if (value.isNotEmpty() && lower in SENSITIVE_EXTRA_KEYS && lower != "s3_secret_key") {
                throw IllegalArgumentException("Session '${site.name}' contains unsupported credential setting '$key'")
            }
        }
        for (text in listOf(
            site.host, site.username, site.password.orEmpty(), site.hostkey.orEmpty(),
            site.remoteDirectory, site.preset, site.proxyMethod, site.proxyHost,
            site.proxyUsername, site.proxyPassword.orEmpty(), site.proxyCommand,
            site.proxyExclude, site.proxyDns, site.tunnelHost, site.tunnelUsername,
            site.tunnelPassword.orEmpty(), site.tunnelHostkey, site.tunnelPassphrase.orEmpty()
        )) {
            require(text.none { it.isISOControl() }) { "Session '${site.name}' contains control characters" }
        }
    }

    private fun buildPortableSessionJson(
        site: ParsedIniSite,
        exportedUsername: String,
        exportedPassword: String
    ): String {
        val tunnelJson = JSONObject()
            .put("enabled", site.tunnelEnabled)
            .put("host", site.tunnelHost)
            .put("port", site.tunnelPort)
            .put("username", site.tunnelUsername)
            .put("hostkey", site.tunnelHostkey)
            .put("local_port", site.tunnelLocalPort)
        if (!site.tunnelPassword.isNullOrEmpty()) tunnelJson.put("password", site.tunnelPassword)

        val extraJson = JSONObject()
        for ((key, value) in site.extraFields.entries.sortedBy { it.key }) {
            val lower = key.lowercase(Locale.ROOT)
            if (lower == "s3_access_key" || lower in SENSITIVE_EXTRA_KEYS || lower in LOCAL_PATH_EXTRA_KEYS) {
                continue
            }
            if (key.isNotEmpty() && key.length <= 128 &&
                key.all { it.isLetterOrDigit() || it == '_' } &&
                value.none { it.isISOControl() }) {
                extraJson.put(key, value)
            }
        }

        val obj = JSONObject()
            .put("name", site.name)
            .put("protocol", site.protocol)
            .put("host", site.host)
            .put("port", site.port)
            .put("username", exportedUsername)
            .put("password", if (exportedPassword.isNotEmpty()) exportedPassword else JSONObject.NULL)
            .put("password_raw", JSONObject.NULL)
            .put("password_error", JSONObject.NULL)
            .put("private_key", JSONObject.NULL)
            .put("hostkey", site.hostkey ?: JSONObject.NULL)
            .put("remote_directory", site.remoteDirectory)
            .put("local_directory", "")
            .put("preset", site.preset)
            .put("last_used", site.lastUsed ?: JSONObject.NULL)
            .put("proxy_method", site.proxyMethod)
            .put("proxy_host", site.proxyHost)
            .put("proxy_port", site.proxyPort)
            .put("proxy_username", site.proxyUsername)
            .put("proxy_password", site.proxyPassword?.takeIf { it.isNotEmpty() } ?: JSONObject.NULL)
            .put("proxy_password_raw", JSONObject.NULL)
            .put("proxy_command", site.proxyCommand)
            .put("proxy_exclude", site.proxyExclude)
            .put("proxy_dns", site.proxyDns)
            .put("proxy_localhost", site.proxyLocalhost)
            .put("proxy_error", JSONObject.NULL)
            .put("tunnel", tunnelJson)
            .put("tunnel_password_raw", JSONObject.NULL)
            .put("tunnel_passphrase", site.tunnelPassphrase?.takeIf { it.isNotEmpty() } ?: JSONObject.NULL)
            .put("tunnel_passphrase_raw", JSONObject.NULL)
            .put("tunnel_error", JSONObject.NULL)
            .put("setting_error", JSONObject.NULL)
            .put("extra_fields", extraJson)
        return obj.toString()
    }

    private fun buildSessionUrl(protocol: String, host: String, port: Int): String {
        if (host.isEmpty()) return "sshboss://saved-session"
        val formattedHost = if (':' in host && !host.startsWith("[")) "[$host]" else host
        val effectivePort = if (port == 0) defaultPortForProtocol(protocol) else port
        return "$protocol://$formattedHost:$effectivePort"
    }

    private fun normalizeProtocol(raw: String?): String = when (raw?.trim()?.lowercase(Locale.ROOT).orEmpty()) {
        "scp" -> "scp"
        "ssh" -> "ssh"
        "ftp" -> "ftp"
        "ftps" -> "ftps"
        "ftpes" -> "ftpes"
        "dav", "http" -> "dav"
        "davs", "https" -> "davs"
        "webdav" -> "webdav"
        "webdavs" -> "webdavs"
        "s3", "s3s" -> "s3"
        "local" -> "local"
        "rdp", "rdps", "msrdp", "ms-rdp" -> "rdp"
        "vnc", "rfb" -> "vnc"
        "spice" -> "spice"
        "x2go", "nx", "nx3" -> "x2go"
        "x11", "x", "waypipe" -> "x11"
        else -> "sftp"
    }

    private fun defaultPortForProtocol(protocol: String): Int = when (protocol) {
        "sftp", "scp", "ssh", "x2go", "x11" -> 22
        "ftp", "ftpes" -> 21
        "ftps" -> 990
        "dav" -> 80
        "davs", "webdav", "webdavs", "s3" -> 443
        "rdp" -> 3389
        "vnc", "spice" -> 5900
        "local" -> 0
        else -> 22
    }

    private fun parseToggleIni(raw: String?): Boolean? = when (raw?.trim()?.lowercase(Locale.ROOT)) {
        null, "" -> null
        "0", "off", "no", "false" -> false
        "1", "2", "on", "yes", "true", "auto", "automatic" -> true
        else -> throw IllegalArgumentException("Invalid toggle value in SSHBoss sessions.ini")
    }

    fun looksLikeSessionsIni(text: String): Boolean {
        var sawSection = false
        for (rawLine in text.lineSequence()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith(";")) continue
            if (trimmed.startsWith("[") && trimmed.endsWith("]") && trimmed.length > 2) {
                sawSection = true
                continue
            }
            if (!sawSection || '=' !in rawLine) return false
        }
        return sawSection
    }

    fun iniContainsSshBoss1Secret(iniText: String): Boolean =
        iniText.lineSequence().any { line ->
            val eq = line.indexOf('=')
            eq > 0 && line.substring(eq + 1).trimStart().startsWith(SshBossCredentials.SSHBOSS1_PREFIX)
        }
}
