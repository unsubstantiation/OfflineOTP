package com.fairuniversal.offlineotp.domain

class SshBossReply(val json: String?, val error: String?) {
    override fun toString() = "SshBossReply(redacted)"
}
internal class SshBossFailure(val code: String) : IllegalArgumentException("SSHBoss operation failed")
internal interface SshBossCrypto {
    fun derive(password: String, salt: ByteArray): ByteArray
    fun open(key: ByteArray, nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray
    fun seal(key: ByteArray, nonce: ByteArray, plaintext: ByteArray, aad: ByteArray): ByteArray
    fun hmac(key: ByteArray, data: ByteArray): ByteArray
}

/** Complete SSHBoss record interpretation. Opaque entry fields and sshboss_* material are retained;
 * no local key/certificate paths are dereferenced. Strings are sensitive immutable snapshots.
 */
class SshBossInterchangeCodec {
    companion object {
        const val VAULT_KEY_LABEL_PREFIX = "SSHBoss vault key v1:"
        const val SESSION = "sshboss_session_json"
        const val KEY_LABEL = "sshboss_ssh_key_label"
        const val TUNNEL_LABEL = "sshboss_tunnel_key_label"
        const val CA_CERT = "sshboss_ca_cert_b64"
        const val TLS_CERT = "sshboss_tls_cert_b64"
        const val TLS_KEY = "sshboss_tls_key_b64"
        const val CACHED_HOSTKEYS = "sshboss_cached_hostkeys_b64"
        const val TRANSFER_PRESET = "sshboss_transfer_preset_b64"
        internal val MAGIC = "SSHBVLT2".encodeToByteArray()
        internal const val PREFIX = "sshboss1$"

        /**
         * The name a session file gets: `key_session_yyyy-MM-dd_HH-mm-ss.json[.aes]`, UTC.
         *
         * Stated once, here and in the companion so that `:core` — compiled for the phone and the
         * desktop — can call it without restating it. It used to be written twice, once here and once
         * in `SshBossCredentials.exportFilename` through `java.text`, character-identical and ready to
         * drift: the phone would have written a name the iPhone could not open.
         */
        fun sessionFilename(epochMillis: Long, plainText: Boolean): String {
            val seconds = (epochMillis / 1000).coerceAtLeast(0)
            val (year, month, day) = civilFromDays(seconds / 86400)
            val daySeconds = seconds % 86400
            fun pad(number: Long, length: Int = 2) = number.toString().padStart(length, '0')
            return "key_session_${pad(year, 4)}-${pad(month)}-${pad(day)}_${pad(daySeconds / 3600)}-${pad(daySeconds / 60 % 60)}-${pad(daySeconds % 60)}.json" + if (plainText) "" else ".aes"
        }

        /** Howard Hinnant's `civil_from_days`, the only calendar arithmetic in the project. */
        private fun civilFromDays(daysSinceEpoch: Long): Triple<Long, Long, Long> {
            val z = daysSinceEpoch + 719_468L
            val era = (if (z >= 0) z else z - 146_096L) / 146_097L
            val doe = z - era * 146_097L
            val yoe = (doe - doe / 1_460L + doe / 36_524L - doe / 146_096L) / 365L
            var year = yoe + era * 400L
            val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
            val mp = (5L * doy + 2L) / 153L
            val day = doy - (153L * mp + 2L) / 5L + 1L
            val month = mp + if (mp < 10L) 3L else -9L
            if (month <= 2L) year += 1L
            return Triple(year, month, day)
        }
    }
    fun isEncrypted(bytes: ByteArray): Boolean = bytes.size >= 8 && MAGIC.indices.all { bytes[it] == MAGIC[it] }
    fun needsMasterKey(bytes: ByteArray): Boolean = try {
        require(bytes.isNotEmpty() && bytes.size <= EntryDocumentCodec.MAX_BYTES && !isEncrypted(bytes))
        val text = text(bytes)
        if (text.startsWith('{')) {
            val root = EntryJsonText.parse(text) as EntryObject
            if (string(root, "sessions_key_b64").isNotBlank()) false else encryptedIni(string(root, "sessions_ini"))
        } else SshBossSessionCodec().parse(text) != null && encryptedIni(text)
    } catch (_: Exception) { false }
    private fun encryptedIni(text: String) = SshBossSessionCodec().parse(text)?.any { section -> section.fields.values.any { it.trimStart().startsWith(PREFIX) } } == true
    internal fun parseMasterKey(bytes: ByteArray): ByteArray {
        if (bytes.size == 32) return bytes.copyOf()
        if (bytes.size > 4096) throw SshBossFailure("INVALID_MASTER_KEY")
        return try {
            val decoded = InterchangeEncoding.unbase64(bytes.decodeToString(throwOnInvalidSequence = true).trim())
            if (decoded.size != 32) { decoded.fill(0); throw SshBossFailure("INVALID_MASTER_KEY") }
            decoded
        } catch (_: Exception) { throw SshBossFailure("INVALID_MASTER_KEY") }
    }
    internal fun importText(input: String, callerKey: ByteArray?, secret: (String, ByteArray) -> String): String {
        require(input.length <= EntryDocumentCodec.MAX_BYTES && EntryDocumentCodec.utf8Size(input) <= EntryDocumentCodec.MAX_BYTES)
        val text = input.removePrefix("\ufeff").trim()
        if (text.startsWith('{')) {
            val bundle = EntryJsonText.parse(text) as EntryObject
            if (bundle["version"] != null) require((bundle["version"] as? EntryNumber)?.decimal == "1")
            val ini = string(bundle, "sessions_ini"); require(ini.isNotBlank())
            val embedded = string(bundle, "sessions_key_b64").trim()
            val key = if (embedded.isEmpty()) null else {
                val encoded = embedded.encodeToByteArray()
                try { parseMasterKey(encoded) } finally { encoded.fill(0) }
            }
            return try { ini(ini, key ?: callerKey, secret) } finally { key?.fill(0) }
        }
        // Numeric/quoted INI section names must not be mistaken for a JSON array.
        if (text.startsWith('[')) {
            val fields = SshBossSessionCodec().parse(text)
            val realIni = fields != null && text.lineSequence().any { line ->
                val trimmed = line.trim(); !trimmed.startsWith('[') && !trimmed.startsWith('#') && !trimmed.startsWith(';') && '=' in trimmed
            }
            if (!realIni) {
                val next = text.drop(1).trimStart()
                val json = next.firstOrNull()?.let { it in "{]\"[0123456789-" } == true ||
                    listOf("null", "true", "false").any { next.startsWith(it + "]") || next.startsWith(it + ",") }
                if (json || fields == null) return importDocument(text)
            }
        }
        return ini(text, callerKey, secret)
    }
    fun importDocument(text: String): String {
        require(text.length <= EntryDocumentCodec.MAX_BYTES && EntryDocumentCodec.utf8Size(text) <= EntryDocumentCodec.MAX_BYTES)
        val root = EntryJsonText.parse(text) as EntryArray
        require(root.values.size in 1..EntryDocumentCodec.MAX_ENTRIES)
        val rows = root.values.map { it as EntryObject }.filter { string(it, "type") in listOf("SSH_KEY", "PASSWORD") }
        require(rows.isNotEmpty())
        data class Link(val host: String, val port: Int, val username: String, val password: String)
        val links = linkedMapOf<String, Link>()
        val logins = rows.filter { string(it, "type") == "PASSWORD" }.associateWith { row ->
            val fields = passwordFields(row)
            val siteText = fields[SESSION].orEmpty()
            val site = if (siteText.isBlank()) null else EntryJsonText.parse(siteText) as EntryObject
            val host = site?.let { string(it, "host") }.orEmpty()
            val user = fields.getValue("username").ifEmpty { site?.let { string(it, "username") }.orEmpty() }
            val tunnel = site?.get("tunnel") as? EntryObject
            fields[KEY_LABEL]?.takeIf { it.isNotBlank() }?.let { label ->
                if (label !in links) links[label] = Link(host, site?.let { int(it, "port", 0) } ?: 0, user, fields.getValue("password"))
            }
            fields[TUNNEL_LABEL]?.takeIf { it.isNotBlank() }?.let { label ->
                if (label !in links) links[label] = Link(tunnel?.let { string(it, "host") }.orEmpty(), tunnel?.let { int(it, "port", 0) } ?: 0,
                    tunnel?.let { string(it, "username") }.orEmpty(), tunnel?.let { string(it, "password") }.orEmpty())
            }
            val updated = row.fields.toMutableMap()
            if (string(row, "issuer").isBlank()) updated["issuer"] = EntryText(host.ifEmpty { hostFromUrl(fields.getValue("url")) })
            EntryObject(updated)
        }
        val result = rows.map { row ->
            if (string(row, "type") == "PASSWORD") logins.getValue(row) else {
                val fields = row.fields.toMutableMap()
                links[string(row, "label")]?.let { link ->
                    fun target(key: String, value: String, max: Int) {
                        if (string(row, key).isEmpty() && value.isNotEmpty() && value.length <= max && value.none { it <= ' ' || it == '\u007f' }) fields[key] = EntryText(value)
                    }
                    target("ssh_host", link.host, 255); target("ssh_username", link.username, 128)
                    if (row["ssh_port"] == null && link.port in 1..65535) fields["ssh_port"] = EntryNumber(link.port.toString())
                    if (string(row, "ssh_password").isEmpty() && link.password.isNotBlank() && link.password.length <= 256 && '\u0000' !in link.password) fields["ssh_password"] = EntryText(link.password)
                    if (string(row, "issuer").isBlank() && (fields["ssh_host"] as? EntryText)?.value?.isNotEmpty() == true) fields["issuer"] = fields.getValue("ssh_host")
                }
                EntryObject(fields)
            }
        }
        return validated(result)
    }
    fun exportPlain(document: String): ByteArray? = try {
        val decoded = EntryDocumentCodec().decode(document).document ?: throw IllegalArgumentException()
        val rows = try { decoded.entries.filter { it.parameters.kind in listOf(EntryRecordKind.SSH_KEY, EntryRecordKind.PASSWORD) }.map { EntryObject(it.fields()) } }
        finally { decoded.destroy() }
        require(rows.isNotEmpty())
        val linked = rows.filter { string(it, "type") == "PASSWORD" }.flatMap { row ->
            val fields = passwordFields(row); listOfNotNull(fields[KEY_LABEL], fields[TUNNEL_LABEL]).map { it.trim() }.filter { it.isNotEmpty() }
        }.toSet()
        val used = mutableSetOf<String>()
        val result = rows.map { row ->
            val fields = row.fields.toMutableMap()
            if (string(row, "type") == "SSH_KEY") {
                require(CredentialMaterialCodec().validateEncoded("SSH_KEY", string(row, "secret")))
                val rawName = string(row, "label")
                val vaultIdentity = rawName.startsWith(VAULT_KEY_LABEL_PREFIX)
                val name = if (vaultIdentity) rawName else rawName.trim().ifEmpty { string(row, "issuer").trim().ifEmpty { "SSH key" } }
                // Standalone vault keys carry an identity/label in this prefix, not an INI
                // section name. Rewriting brackets or trailing whitespace loses source data.
                val base = if (vaultIdentity || name in linked) name else sanitize(name)
                var unique = base; var counter = 2
                while (!used.add(unique)) unique = "$base (${counter++})"
                fields["label"] = EntryText(unique)
            } else {
                // Validate but retain the original PWD1 framing, exact field spelling/order,
                // and every opaque extension column. No filtering or reserialization is needed.
                passwordFields(row)
                fields["label"] = EntryText(sanitize(string(row, "label").ifEmpty { string(row, "issuer") }))
            }
            EntryObject(fields)
        }
        validated(result).encodeToByteArray(throwOnInvalidSequence = true)
    } catch (_: Exception) { null }
    private fun ini(text: String, key: ByteArray?, decrypt: (String, ByteArray) -> String): String {
        val sections = SshBossSessionCodec().parse(text) ?: throw SshBossFailure("INVALID_FORMAT")
        return validated(sections.map { section ->
            val map = section.fields.toMutableMap()
            fun take(name: String, default: String = "") = map.remove(name) ?: default
            fun number(name: String, default: Int): Int = take(name).trim().toIntOrNull() ?: default
            fun secret(name: String): String {
                val value = take(name)
                return if (value.startsWith(PREFIX)) decrypt(value, key ?: throw SshBossFailure("MISSING_MASTER_KEY")) else value
            }
            val proto = protocol(take("protocol")); val host = take("host")
            val port = number("port", defaultPort(proto)).takeIf { it in 1..65535 } ?: defaultPort(proto)
            val user = take("username"); val password = secret("password")
            val site = linkedMapOf<String, EntryValue>("name" to EntryText(section.name), "protocol" to EntryText(proto),
                "host" to EntryText(host), "port" to EntryNumber(port.toString()))
            fun textField(name: String) { site[name] = EntryText(take(name)) }
            fun secretField(name: String) { site[name] = EntryText(secret(name)) }
            // Preserve private-key paths/material, local directories, extensions and exact Int64
            // timestamps as metadata. No filesystem reads or silent credential-field filtering.
            for (name in listOf("private_key", "hostkey", "remote_directory", "local_directory", "preset", "proxy_method", "proxy_host",
                "proxy_username", "proxy_command", "proxy_exclude", "proxy_dns")) textField(name)
            val last = take("last_used").trim()
            site["last_used"] = last.toLongOrNull()?.let { EntryNumber(it.toString()) } ?: EntryNull
            if (last.isNotEmpty()) site["last_used_raw"] = EntryText(last)
            site["proxy_port"] = EntryNumber(number("proxy_port", 0).toString())
            site["proxy_localhost"] = EntryBoolean(toggle(take("proxy_localhost")))
            secretField("proxy_password"); secretField("key_password"); secretField("tunnel_passphrase")
            val tunnel = linkedMapOf<String, EntryValue>("enabled" to EntryBoolean(toggle(take("tunnel"))))
            for ((source, dest) in listOf("tunnel_host" to "host", "tunnel_username" to "username", "tunnel_hostkey" to "hostkey", "tunnel_private_key" to "private_key")) tunnel[dest] = EntryText(take(source))
            tunnel["password"] = EntryText(secret("tunnel_password"))
            tunnel["port"] = EntryNumber(number("tunnel_port", 22).toString()); tunnel["local_port"] = EntryNumber(number("tunnel_local_port", 0).toString())
            site["tunnel"] = EntryObject(tunnel)
            val s3User = take("s3_access_key"); val s3Secret = secret("s3_secret_key")
            val actualUser = user.ifEmpty { s3User }; val actualPassword = password.ifEmpty { s3Secret }
            site["username"] = EntryText(actualUser); site["password"] = EntryText(actualPassword)
            site["s3_access_key"] = EntryText(s3User); site["s3_secret_key"] = EntryText(s3Secret)
            site["extra_fields"] = EntryObject(map.mapValues { EntryText(it.value) })
            val urlHost = if (':' in host && !host.startsWith('[')) "[$host]" else host
            val url = if (host.isEmpty()) "sshboss://saved-session" else "$proto://$urlHost:${if (port == 0) defaultPort(proto) else port}"
            EntryObject(linkedMapOf("type" to EntryText("PASSWORD"), "label" to EntryText(section.name), "issuer" to EntryText(host.ifEmpty { "SSHBoss" }),
                "secret" to EntryText(encodePassword(linkedMapOf("url" to url, "username" to actualUser, "password" to actualPassword, SESSION to EntryObject(site).json()))),
                "digits" to EntryNumber("6"), "algorithm" to EntryText("SHA1"), "thumbnail" to EntryText("Default"), "last_used" to EntryNumber("0"),
                "used_frequency" to EntryNumber("0"), "tags" to EntryArray(emptyList())))
        })
    }
    private fun validated(rows: List<EntryObject>): String {
        val text = EntryArray(rows).json()
        val parsed = EntryDocumentCodec().decode(text).document ?: throw SshBossFailure("INVALID_FORMAT")
        try {
            for (row in parsed.entries) require(CredentialMaterialCodec().validateEncoded(row.parameters.kind.name, row.encodedPayload))
        } finally { parsed.destroy() }
        return text
    }
    private fun passwordFields(row: EntryObject): Map<String, String> {
        val bytes = InterchangeEncoding.unbase32(string(row, "secret"))
        val decoded = try { CredentialMaterialCodec().passwordDecode(bytes) ?: throw IllegalArgumentException() } finally { bytes.fill(0) }
        return decoded.names.indices.associate { decoded.names[it].trim().lowercase() to decoded.values[it] }
    }
    private fun encodePassword(fields: Map<String, String>): String {
        val bytes = CredentialMaterialCodec().passwordEncode(fields.keys.toList(), fields.values.toList()) ?: throw SshBossFailure("INVALID_FORMAT")
        return try { InterchangeEncoding.base32(bytes) } finally { bytes.fill(0) }
    }
    private fun string(obj: EntryObject, key: String): String = when (val value = obj[key]) {
        null, EntryNull -> ""
        is EntryText -> value.value
        else -> throw SshBossFailure("INVALID_FORMAT")
    }
    private fun int(obj: EntryObject, key: String, default: Int) = (obj[key] as? EntryNumber)?.decimal?.toIntOrNull() ?: default
    private fun text(bytes: ByteArray) = bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\ufeff").trim()
    private fun sanitize(text: String) = text.replace('[', '(').replace(']', ')').trim().ifEmpty { "Saved session" }
    private fun hostFromUrl(url: String): String {
        val host = url.substringAfter("://", "").substringBefore('/').substringAfterLast('@')
        return if (host.startsWith('[')) host.substringAfter('[').substringBefore(']') else host.substringBefore(':')
    }
    private fun toggle(raw: String) = raw.trim().lowercase() in listOf("1", "2", "on", "yes", "true", "auto", "automatic")
    private fun protocol(raw: String) = when (val value = raw.trim().lowercase()) {
        "scp", "ssh", "ftp", "ftps", "ftpes", "dav", "davs", "webdav", "webdavs", "s3", "local", "rdp", "vnc", "spice", "x2go", "x11" -> value
        "http" -> "dav"; "https" -> "davs"; "s3s" -> "s3"; "rdps", "msrdp", "ms-rdp" -> "rdp"; "rfb" -> "vnc"
        "nx", "nx3" -> "x2go"; "x", "waypipe" -> "x11"; else -> "sftp"
    }
    private fun defaultPort(protocol: String) = when (protocol) {
        "ftp", "ftpes" -> 21; "ftps" -> 990; "dav" -> 80; "davs", "webdav", "webdavs", "s3" -> 443
        "rdp" -> 3389; "vnc", "spice" -> 5900; "local" -> 0; else -> 22
    }
    fun filename(epochMillis: Long, plainText: Boolean): String = sessionFilename(epochMillis, plainText)
}
