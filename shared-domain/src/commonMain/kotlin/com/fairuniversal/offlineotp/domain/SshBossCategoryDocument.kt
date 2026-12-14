package com.fairuniversal.offlineotp.domain

/** Projects only sessions and SSH key material out of an authenticated category document.
 * Other categories are neither interpreted nor copied into entry extensions. Never opens paths.
 */
internal class SshBossCategoryDocument {
    private fun text(obj: EntryObject, name: String): String = when (val value = obj[name]) {
        null, EntryNull -> ""
        is EntryText -> value.value
        else -> throw IllegalArgumentException("Invalid SSHBoss field")
    }
    private fun id(value: String) { require(value.length == 32 && value.all { it in '0'..'9' || it in 'a'..'f' }) }
    private fun row(type: String, label: String, issuer: String, bytes: ByteArray): EntryObject = try {
        EntryObject(linkedMapOf("type" to EntryText(type), "label" to EntryText(label), "issuer" to EntryText(issuer),
            "secret" to EntryText(InterchangeEncoding.base32(bytes)), "digits" to EntryNumber("6"),
            "algorithm" to EntryText("SHA1"), "thumbnail" to EntryText("Default"),
            "last_used" to EntryNumber("0"), "used_frequency" to EntryNumber("0")))
    } finally { bytes.fill(0) }

    fun decode(input: String): String {
        require(EntryDocumentCodec.utf8Size(input) <= EntryDocumentCodec.MAX_BYTES)
        val root = EntryJsonText.parse(input) as EntryObject
        require(root.fields.keys == setOf("schema", "categories"))
        require((root["schema"] as? EntryNumber)?.decimal == "1")
        val categories = root["categories"] as EntryObject
        fun category(name: String): Map<String, EntryValue> {
            val value = categories[name] ?: return emptyMap()
            val items = (value as EntryObject).fields
            require(items.size <= EntryDocumentCodec.MAX_ENTRIES)
            return items
        }
        val privateKeys = category("ssh_keys")
        val result = mutableListOf<EntryObject>()
        val labels = linkedMapOf<String, String>()
        for ((identity, value) in privateKeys) {
            id(identity)
            val key = value as EntryObject
            require(key.fields.keys == setOf("private_b64", "label", "public_key"))
            val label = text(key, "label"); val public = text(key, "public_key")
            require(EntryDocumentCodec.utf8Size(label) <= 512 && EntryDocumentCodec.utf8Size(public) <= 32768)
            val privateBytes = InterchangeEncoding.unbase64(text(key, "private_b64"))
            val private = try {
                require(privateBytes.isNotEmpty() && privateBytes.size <= 32768)
                privateBytes.decodeToString(throwOnInvalidSequence = true)
            } finally { privateBytes.fill(0) }
            val display = AccountName.of(null, label, "SSHBoss key", 220) + " [$identity]"
            labels[identity] = display
            result.add(row("SSH_KEY", display, "", requireNotNull(CredentialMaterialCodec().sshEncode(public, private))))
        }
        // Public-only keys are also SSH keys; no TLS blobs or cached host-key trust is imported.
        for ((identity, value) in category("public_keys")) {
            id(identity); require(identity !in labels)
            val public = (value as EntryText).value
            val display = "SSHBoss public key [$identity]"
            labels[identity] = display
            result.add(row("SSH_KEY", display, "", requireNotNull(CredentialMaterialCodec().sshEncode(public, ""))))
        }
        fun reference(path: String): String {
            if (path.isEmpty()) return ""
            require(path.startsWith("vaultkey://"))
            val key = path.removePrefix("vaultkey://")
            id(key)
            require(key in privateKeys)
            return requireNotNull(labels[key]) { "Missing SSHBoss key" }
        }
        for ((identity, value) in category("sessions")) {
            val original = value as EntryObject
            val name = text(original, "name")
            require(name.isNotBlank() && EntryDocumentCodec.utf8Size(name) <= 1024 && name.none { it.code < 32 || it.code in 127..159 } && name.lowercaseAscii() == identity)
            for ((field, content) in original.fields) {
                if (field.endsWith("_raw") || field.endsWith("_error")) require(content == EntryNull)
            }
            val host = text(original, "host"); val protocol = text(original, "protocol")
            require(protocol in setOf("sftp", "scp", "ssh", "ftp", "ftps", "ftpes", "dav", "davs", "webdav", "webdavs", "s3", "local", "rdp", "vnc", "spice", "x2go", "x11"))
            val port = (original["port"] as? EntryNumber)?.decimal?.toIntOrNull() ?: throw IllegalArgumentException()
            require(port in 0..65535)
            // Explicit credential/connection projection: never preserve arbitrary settings as opaque JSON.
            val siteFields = setOf("name", "protocol", "host", "port", "username", "password", "key_passphrase",
                "private_key", "remote_directory", "proxy_method", "proxy_host", "proxy_port", "proxy_username",
                "proxy_password", "proxy_command", "proxy_exclude", "proxy_dns", "proxy_localhost", "tunnel_passphrase")
            val site = original.fields.filterKeys { it in siteFields }.toMutableMap()
            val tunnel = (original["tunnel"] as? EntryObject) ?: throw IllegalArgumentException()
            site["tunnel"] = EntryObject(tunnel.fields.filterKeys {
                it in setOf("enabled", "host", "port", "username", "password", "keyfile", "local_port")
            })
            val extra = original["extra_fields"] as? EntryObject
            if (extra != null) site["extra_fields"] = EntryObject(extra.fields.filterKeys {
                it in setOf("s3_access_key", "s3_secret_key", "s3_session_token", "s3_region", "s3_endpoint", "s3_bucket")
            })
            val fields = linkedMapOf("url" to if (host.isEmpty()) "sshboss://saved-session" else
                "$protocol://${if (':' in host) "[$host]" else host}:$port",
                "username" to text(original, "username").ifEmpty { if (protocol == "s3" && extra != null) text(extra, "s3_access_key") else "" },
                "password" to text(original, "password").ifEmpty { if (protocol == "s3" && extra != null) text(extra, "s3_secret_key") else "" })
            val keyLabel = reference(text(original, "private_key"))
            val tunnelLabel = reference(text(tunnel, "keyfile"))
            if (keyLabel.isNotEmpty()) fields[SshBossInterchangeCodec.KEY_LABEL] = keyLabel
            if (tunnelLabel.isNotEmpty()) fields[SshBossInterchangeCodec.TUNNEL_LABEL] = tunnelLabel
            fields[SshBossInterchangeCodec.SESSION] = EntryObject(site).json()
            val encoded = requireNotNull(CredentialMaterialCodec().passwordEncode(fields.keys.toList(), fields.values.toList()))
            result.add(row("PASSWORD", AccountName.of(null, name, "SSHBoss session"), host, encoded))
        }
        require(result.isNotEmpty() && result.size <= EntryDocumentCodec.MAX_ENTRIES)
        // Reuse credential validation and connection enrichment; excluded categories never reach it.
        return SshBossInterchangeCodec().importDocument(EntryArray(result).json())
    }
    private fun String.lowercaseAscii(): String = map { if (it in 'A'..'Z') it + 32 else it }.joinToString("")
}
