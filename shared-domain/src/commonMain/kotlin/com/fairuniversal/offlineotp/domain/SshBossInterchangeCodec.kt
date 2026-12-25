package com.fairuniversal.offlineotp.domain

class SshBossReply(val json: String?, val error: String?) {
    override fun toString() = "SshBossReply(redacted)"
}
internal class SshBossFailure(val code: String) : IllegalArgumentException("SSHBoss operation failed")

/** Complete SSHBoss record interpretation. Opaque entry fields and sshboss_* material are retained;
 * no local key/certificate paths are dereferenced. Strings are sensitive immutable snapshots.
 */
class SshBossInterchangeCodec {
    companion object {
        const val VAULT_KEY_LABEL_PREFIX = "SSHBoss vault key v1:"
        const val SESSION = "sshboss_session_json"
        const val KEY_LABEL = "sshboss_ssh_key_label"
        const val TUNNEL_LABEL = "sshboss_tunnel_key_label"

        /**
         * The name a session file gets: `key_session_yyyy-MM-dd_HH-mm-ss.json[.aes]`, UTC.
         *
         * Stated once, so every client writes the name another one opens.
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
    private fun string(obj: EntryObject, key: String): String = when (val value = obj[key]) {
        null, EntryNull -> ""
        is EntryText -> value.value
        else -> throw SshBossFailure("INVALID_FORMAT")
    }
    private fun int(obj: EntryObject, key: String, default: Int) = (obj[key] as? EntryNumber)?.decimal?.toIntOrNull() ?: default
    private fun sanitize(text: String) = text.replace('[', '(').replace(']', ')').trim().ifEmpty { "Saved session" }
    private fun hostFromUrl(url: String): String {
        val host = url.substringAfter("://", "").substringBefore('/').substringAfterLast('@')
        return if (host.startsWith('[')) host.substringAfter('[').substringBefore(']') else host.substringBefore(':')
    }
    fun filename(epochMillis: Long, plainText: Boolean): String = sessionFilename(epochMillis, plainText)
}
