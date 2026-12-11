package com.fairuniversal.offlineotp.Utilities

import org.apache.commons.codec.binary.Base32
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import com.fairuniversal.offlineotp.Database.Entry
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * SSH-key and login-credential rows of a LinSCP vault: the JSON shape, the canonical Base32
 * secrets, the columns, and the row validation. Decodes mixed vaults preserving order, and
 * encodes entries back for export. `SSH_KEY` rows are enriched with the connection host/port
 * found on the paired `PASSWORD` row when they carry one.
 */
internal object LinScpRows {

    private const val PASSWORD_FIELD_BYTE_LIMIT =
        com.fairuniversal.offlineotp.domain.CredentialMaterialCodec.MAX_PASSWORD_FIELD_BYTES


    private data class KeyLinkInfo(
        val host: String,
        val port: Int,
        val username: String,
        val password: String
    )

    fun parseVaultEntries(array: JSONArray): ArrayList<Entry> {
        val rawSshRows = ArrayList<JSONObject>()
        val rawLoginRows = ArrayList<JSONObject>()
        val orderedKinds = ArrayList<Pair<String, Int>>()

        for (index in 0 until array.length()) {
            val item = array.opt(index) as? JSONObject
                ?: throw IllegalArgumentException("Entry ${index + 1} is not a JSON object")
            val kind = LinScpText.nonNullString(item, "type")
            when (kind) {
                "SSH_KEY" -> {
                    orderedKinds.add("SSH_KEY" to rawSshRows.size)
                    rawSshRows.add(item)
                }
                "PASSWORD" -> {
                    orderedKinds.add("PASSWORD" to rawLoginRows.size)
                    rawLoginRows.add(item)
                }
                else -> {
                    // Non-SSH/login OfflineOTP entries in a mixed vault are ignored, matching LinSCP.
                }
            }
        }

        val keyLinks = HashMap<String, KeyLinkInfo>()
        val decodedLogins = ArrayList<Entry>(rawLoginRows.size)
        val decodedKeys = ArrayList<Entry>(rawSshRows.size)
        try {
            for ((idx, row) in rawLoginRows.withIndex()) {
                val (entry, links) = decodeLoginRow(row, idx)
                decodedLogins.add(entry)
                for ((keyLabel, info) in links) {
                    keyLinks.putIfAbsent(keyLabel, info)
                }
            }
            for ((idx, row) in rawSshRows.withIndex()) {
                decodedKeys.add(decodeSshRow(row, idx, keyLinks))
            }

            val result = ArrayList<Entry>(decodedKeys.size + decodedLogins.size)
            for ((kind, subIndex) in orderedKinds) {
                if (kind == "SSH_KEY") result.add(decodedKeys[subIndex])
                else result.add(decodedLogins[subIndex])
            }
            require(result.isNotEmpty()) { "The LinSCP vault contains no SSH keys or login entries" }
            return result
        } catch (error: RuntimeException) {
            decodedLogins.forEach { it.destroy() }
            decodedKeys.forEach { it.destroy() }
            throw error
        }
    }

    private fun decodeSshRow(
        row: JSONObject,
        index: Int,
        keyLinks: Map<String, KeyLinkInfo>
    ): Entry {
        val label = requiredText(row, "label", index)
        validateLabel(label, index)
        val secretBytes = decodeCanonicalBase32(row, index, SshKeyMaterial.MAX_ENCODED_BYTES)
        val keys = try {
            SshKeyMaterial.decode(secretBytes)
        } finally {
            secretBytes.fill(0)
        }
        validateKeyText(keys.publicKey, "Public key")
        validateKeyText(keys.privateKey, "Private key")

        var host = optionalText(row, "ssh_host", index).orEmpty()
        var port = optionalPort(row, "ssh_port", index)
        var username = optionalText(row, "ssh_username", index).orEmpty()
        var password = optionalText(row, "ssh_password", index).orEmpty()

        val linked = keyLinks[label]
        if (linked != null) {
            if (host.isEmpty() && isValidSshToken(linked.host, SshConnection.MAX_HOST_CHARS)) {
                host = linked.host
            }
            if (port == 0 && linked.port in SshConnection.MIN_PORT..SshConnection.MAX_PORT) {
                port = linked.port
            }
            if (username.isEmpty() && isValidSshToken(linked.username, SshConnection.MAX_USERNAME_CHARS)) {
                username = linked.username
            }
            if (password.isEmpty() && isValidSshPassword(linked.password)) {
                password = linked.password
            }
        }

        val connection = SshConnection.of(host, port, username, password)
        val storedIssuer = optionalText(row, "issuer", index).orEmpty()
        val issuer = storedIssuer.ifBlank { connection?.host.orEmpty() }
        val tags = optionalTags(row, index)
        return Entry.sshKey(keys.publicKey, keys.privateKey, issuer, label, tags, connection)
    }

    private fun decodeLoginRow(
        row: JSONObject,
        index: Int
    ): Pair<Entry, Map<String, KeyLinkInfo>> {
        val label = requiredText(row, "label", index)
        validateLabel(label, index)
        val secretBytes = decodeCanonicalBase32(row, index, PasswordMaterial.MAX_BYTES)
        val fields = try {
            PasswordMaterial.decode(secretBytes)
        } finally {
            secretBytes.fill(0)
        }

        val columns = fields.columns()
        val orderedPairs = ArrayList<Pair<String, String>>(columns.size)
        val byLower = LinkedHashMap<String, String>()
        for (i in columns.indices) {
            val name = columns[i]
            val value = fields.valueAt(i)
            validatePasswordText(name, "Login field name", index)
            validatePasswordText(value, "Login field value", index)
            val norm = name.trim().lowercase(Locale.ROOT)
            require(byLower.put(norm, value) == null) { "Entry ${index + 1} has duplicate login field names" }
            orderedPairs.add(name to value)
        }

        val url = byLower["url"] ?: throw IllegalArgumentException("Entry ${index + 1} has no URL field")
        val username = byLower["username"] ?: throw IllegalArgumentException("Entry ${index + 1} has no username field")
        val password = byLower["password"] ?: throw IllegalArgumentException("Entry ${index + 1} has no password field")

        val sessionJson = byLower[LinScpCredentials.SESSION_JSON_COLUMN].orEmpty()
        var sessionHost = ""
        var sessionPort = 0
        var sessionUser = username
        var tunnelHost = ""
        var tunnelPort = 0
        var tunnelUser = ""
        var tunnelPassword = ""
        if (sessionJson.isNotEmpty()) {
            InputPolicy.jsonDepth(sessionJson)
            val site = try {
                JSONObject(sessionJson)
            } catch (error: JSONException) {
                throw IllegalArgumentException("Entry ${index + 1} has invalid linscp_session_json", error)
            }
            sessionHost = LinScpText.nonNullString(site, "host")
            sessionPort = site.optInt("port", 0).takeIf { it in 1..65535 } ?: 0
            if (sessionUser.isEmpty()) sessionUser = LinScpText.nonNullString(site, "username")
            val tunnel = site.opt("tunnel") as? JSONObject
            if (tunnel != null) {
                tunnelHost = LinScpText.nonNullString(tunnel, "host")
                tunnelPort = tunnel.optInt("port", 0).takeIf { it in 1..65535 } ?: 0
                tunnelUser = LinScpText.nonNullString(tunnel, "username")
                tunnelPassword = LinScpText.nonNullString(tunnel, "password")
            }
        }

        val links = LinkedHashMap<String, KeyLinkInfo>()
        val mainKeyLabel = byLower[LinScpCredentials.SSH_KEY_LABEL_COLUMN].orEmpty()
        if (mainKeyLabel.isNotEmpty()) {
            links[mainKeyLabel] = KeyLinkInfo(sessionHost, sessionPort, sessionUser, password)
        }
        val tunnelKeyLabel = byLower[LinScpCredentials.TUNNEL_KEY_LABEL_COLUMN].orEmpty()
        if (tunnelKeyLabel.isNotEmpty()) {
            links[tunnelKeyLabel] = KeyLinkInfo(tunnelHost, tunnelPort, tunnelUser, tunnelPassword)
        }

        val storedIssuer = optionalText(row, "issuer", index).orEmpty()
        val issuer = storedIssuer.ifBlank { sessionHost }.ifBlank { LinScpText.hostFromUrl(url) }
        val tags = optionalTags(row, index)
        val entry = Entry.passwordFields(label, issuer, orderedPairs, tags)
        return entry to links
    }

    fun encodeSshEntryForLinScp(
        entry: Entry,
        linkedKeyLabels: Set<String>,
        usedKeyLabels: MutableSet<String>
    ): JSONObject {
        val keys = entry.getSshKeys()
        validateKeyText(keys.publicKey, "Public key")
        validateKeyText(keys.privateKey, "Private key")
        val rawMaterial = SshKeyMaterial.encode(keys.publicKey, keys.privateKey)
        val secretBase32 = try {
            String(Base32().encode(rawMaterial), StandardCharsets.US_ASCII)
        } finally {
            rawMaterial.fill(0)
        }

        val rawLabel = entry.getLabel().trim().ifEmpty {
            entry.getIssuer().trim().ifEmpty { "SSH key" }
        }
        val baseLabel = if (rawLabel in linkedKeyLabels) {
            rawLabel
        } else {
            sanitizeLinScpSessionName(rawLabel)
        }
        val uniqueLabel = deduplicateLabel(baseLabel, usedKeyLabels)
        validateLabel(uniqueLabel, 0)

        val obj = baseEntryJson("SSH_KEY", entry.getIssuer(), uniqueLabel, secretBase32, entry.getTags())
        val conn = entry.getSshConnection()
        if (conn != null) {
            if (conn.host.isNotEmpty()) obj.put("ssh_host", conn.host)
            if (conn.port in SshConnection.MIN_PORT..SshConnection.MAX_PORT) obj.put("ssh_port", conn.port)
            if (conn.username.isNotEmpty()) obj.put("ssh_username", conn.username)
            if (conn.password.isNotEmpty()) obj.put("ssh_password", conn.password)
        }
        return obj
    }

    fun encodePasswordEntryForLinScp(entry: Entry): JSONObject {
        val fields = entry.getPasswordFields()
        val url = fields.value("url")
        val username = fields.value("username")
        val password = fields.value("password")
        validatePasswordText(url, "URL", 0)
        validatePasswordText(username, "Username", 0)
        validatePasswordText(password, "Password", 0)

        val exportPairs = ArrayList<Pair<String, String>>()
        exportPairs.add("url" to url)
        exportPairs.add("username" to username)
        exportPairs.add("password" to password)

        val extraLinScp = fields.columns()
            .map { it.trim() }
            .filter { it.lowercase(Locale.ROOT).startsWith("linscp_") }
            .sortedBy { it.lowercase(Locale.ROOT) }
        for (col in extraLinScp) {
            val norm = col.lowercase(Locale.ROOT)
            val value = fields.value(col)
            validatePasswordText(norm, "Metadata column", 0)
            validatePasswordText(value, "Metadata value", 0)
            exportPairs.add(norm to value)
        }

        val rawMaterial = PasswordMaterial.encodeFields(exportPairs)
        val secretBase32 = try {
            String(Base32().encode(rawMaterial), StandardCharsets.US_ASCII)
        } finally {
            rawMaterial.fill(0)
        }

        val rawLabel = entry.getLabel().trim().ifEmpty {
            entry.getIssuer().trim().ifEmpty { "Saved session" }
        }
        val cleanLabel = sanitizeLinScpSessionName(rawLabel)
        validateLabel(cleanLabel, 0)
        return baseEntryJson("PASSWORD", entry.getIssuer(), cleanLabel, secretBase32, entry.getTags())
    }

    private fun baseEntryJson(
        kind: String,
        issuer: String,
        label: String,
        secretBase32: String,
        tags: List<String>
    ): JSONObject {
        val tagsArray = JSONArray()
        for (tag in tags) tagsArray.put(tag)
        return JSONObject()
            .put("secret", secretBase32)
            .put("issuer", issuer)
            .put("label", label)
            .put("digits", 6)
            .put("type", kind)
            .put("algorithm", "SHA1")
            .put("thumbnail", "")
            .put("last_used", 0)
            .put("used_frequency", 0)
            .put("tags", tagsArray)
    }

    private fun decodeCanonicalBase32(row: JSONObject, index: Int, maxDecoded: Int): ByteArray {
        val encoded = requiredText(row, "secret", index)
        require(encoded.length <= maxDecoded * 2) { "Entry ${index + 1} secret exceeds its size limit" }
        val normalized = encoded.trim().uppercase(Locale.ROOT)
        val codec = Base32()
        val bytes = codec.decode(normalized)
        val reencoded = String(codec.encode(bytes), StandardCharsets.US_ASCII)
        if (bytes.isEmpty() || bytes.size > maxDecoded || reencoded != normalized) {
            bytes.fill(0)
            throw IllegalArgumentException("Entry ${index + 1} has non-canonical or oversized Base32 secret")
        }
        return bytes
    }

    private fun requiredText(row: JSONObject, field: String, index: Int): String {
        val value = row.opt(field)
        return value as? String ?: throw IllegalArgumentException("Entry ${index + 1} is missing '$field'")
    }

    private fun optionalText(row: JSONObject, field: String, index: Int): String? {
        if (!row.has(field)) return null
        val value = row.opt(field)
        if (value == null || value === JSONObject.NULL) return null
        return value as? String ?: throw IllegalArgumentException("Entry ${index + 1} has invalid '$field'")
    }

    private fun optionalPort(row: JSONObject, field: String, index: Int): Int {
        if (!row.has(field)) return 0
        val value = row.opt(field)
        if (value == null || value === JSONObject.NULL) return 0
        val number = (value as? Number)?.toLong()
            ?: throw IllegalArgumentException("Entry ${index + 1} has invalid '$field'")
        require(number in SshConnection.MIN_PORT.toLong()..SshConnection.MAX_PORT.toLong()) {
            "Entry ${index + 1} has out-of-range '$field'"
        }
        return number.toInt()
    }

    private fun optionalTags(row: JSONObject, index: Int): ArrayList<String> {
        val out = ArrayList<String>()
        if (!row.has("tags")) return out
        val raw = row.opt("tags")
        if (raw == null || raw === JSONObject.NULL) return out
        val arr = raw as? JSONArray ?: throw IllegalArgumentException("Entry ${index + 1} has invalid tags")
        require(arr.length() <= InputPolicy.MAX_TAGS) { "Entry ${index + 1} has too many tags" }
        for (i in 0 until arr.length()) {
            val tag = arr.opt(i) as? String ?: throw IllegalArgumentException("Entry ${index + 1} has non-text tag")
            require(tag.length <= InputPolicy.MAX_TAG_CHARS && tag.none { it.isISOControl() }) {
                "Entry ${index + 1} has invalid tag"
            }
            out.add(tag)
        }
        return out
    }

    private fun validateLabel(label: String, index: Int) {
        require(label.trim().isNotEmpty() && label.length <= InputPolicy.MAX_TEXT_CHARS &&
                label.none { it.isISOControl() }) {
            "Entry ${index + 1} has an invalid label"
        }
    }

    private fun validateKeyText(value: String, label: String) {
        require(value.none { it.isISOControl() && it != '\n' && it != '\r' && it != '\t' }) {
            "$label contains unsupported control characters"
        }
    }

    private fun validatePasswordText(value: String, label: String, index: Int) {
        val utf8Len = value.toByteArray(StandardCharsets.UTF_8).size
        require(utf8Len <= PASSWORD_FIELD_BYTE_LIMIT && value.none { it.isISOControl() }) {
            "Entry ${index + 1}: $label exceeds OfflineOTP/LinSCP text limits"
        }
    }

    private fun isValidSshToken(value: String, maxChars: Int): Boolean =
        value.isNotEmpty() && value.length <= maxChars && value.none { it.isWhitespace() || it.isISOControl() }

    private fun isValidSshPassword(value: String): Boolean =
        value.trim().isNotEmpty() && value.length <= SshConnection.MAX_PASSWORD_CHARS &&
                value.none { it.isISOControl() }

    private fun sanitizeLinScpSessionName(raw: String): String =
        raw.replace('[', '(').replace(']', ')').trim().ifEmpty { "Saved session" }

    private fun deduplicateLabel(base: String, seen: MutableSet<String>): String {
        if (seen.add(base)) return base
        var suffix = 2
        while (true) {
            val candidate = "$base ($suffix)"
            if (seen.add(candidate)) return candidate
            suffix++
        }
    }
}
