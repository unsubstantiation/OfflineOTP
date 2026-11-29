package com.fairuniversal.offlineotp.domain

/** Thunderbird account assembly. UUID entropy is supplied by the platform; CSV and policy are shared. */
class ThunderbirdEntryCodec {
    private data class Host(val host: String, val port: Int, val encryption: Int, val protocol: Int, val scheme: String)
    private data class Login(val index: Int, val user: String, val password: String, val host: Host)
    private fun host(raw: String): Host {
        val text = raw.trim()
        val scheme = if ("://" in text) text.substringBefore("://").lowercase()
            else if ("pop" in text.lowercase()) "pop" else if ("smtp" in text.lowercase()) "smtp" else "imap"
        val remainder = if ("://" in text) text.substringAfter("://") else text
        if (scheme == "mailbox") return Host(remainder.substringAfterLast('@').trim().ifEmpty { "localhost" }.take(255), 993, 0, 0, "imap")
        val authority = remainder.substringBefore('/').substringBefore('?').substringAfterLast('@').trim()
        val name = authority.substringBefore(':').trim().ifEmpty { "mail.example.com" }
        val port = if (':' in authority) authority.substringAfter(':').trim().toIntOrNull() else null
        val effectivePort = port ?: when (scheme) { "pop", "pop3" -> 995; "smtp" -> 465; else -> 993 }
        return Host(name, effectivePort, if (effectivePort in listOf(143, 110, 587, 25)) 1 else 0,
            if ("pop" in scheme || effectivePort in listOf(110, 995)) 1 else 0, scheme)
    }
    fun importFile(bytes: ByteArray, now: Long, uuid: () -> String): EntryMutationResult = try {
        val table = ThunderbirdCsvCodec.parse(bytes) as? ThunderbirdCsvCodec.Result.Success ?: throw IllegalArgumentException()
        val names = table.columns.map { it.trim().lowercase() }
        fun column(aliases: List<String>) = names.indexOfFirst { it in aliases }.also { require(it >= 0) }
        val server = column(listOf("hostname", "host", "url", "login_uri", "origin"))
        val user = column(listOf("username", "login_username", "user"))
        val password = column(listOf("password", "login_password", "pass"))
        val rows = table.rows.mapIndexed { index, row ->
            val origin = row.valueAt(server).trim(); val username = row.valueAt(user).trim(); val secret = row.valueAt(password)
            require(origin.isNotEmpty() && username.isNotEmpty() && listOf(origin, username, secret).all { it.length <= 16384 })
            Login(index, username, secret, host(origin))
        }
        require(rows.size in 1..EntryDocumentCodec.MAX_ENTRIES)
        val records = rows.groupBy { it.user.lowercase() }.values.map { group ->
            val incoming = group.firstOrNull { it.host.scheme in listOf("imap", "pop", "pop3", "mailbox") || it.host.protocol == 1 } ?: group.first()
            val outgoing = group.filter { it.index != incoming.index && (it.host.scheme == "smtp" || it.host.host != incoming.host.host || group.size > 1) }.ifEmpty { listOf(incoming) }
            require(outgoing.size <= 128)
            val address = if ('@' in incoming.user) incoming.user else "${incoming.user}@${incoming.host.host}"
            val display = incoming.user.substringBefore('@').ifBlank { address }
            val first = outgoing.first()
            val draft = mapOf("name" to display, "address" to address, "inHost" to incoming.host.host,
                "inPort" to incoming.host.port.toString(), "inEnc" to incoming.host.encryption.toString(),
                "inProto" to incoming.host.protocol.toString(), "inUser" to incoming.user, "inPass" to incoming.password,
                "outHost" to first.host.host, "outPort" to first.host.port.toString(), "outEnc" to first.host.encryption.toString(),
                "outUser" to first.user, "outPass" to first.password)
            val material = EmailEntryCodec().manualAccount(null, draft, uuid(), uuid()).materialJson ?: throw IllegalArgumentException()
            val root = EntryJsonText.parse(material) as EntryObject
            val account = root["fairmail_account"] as EntryObject
            val primary = ((root["fairmail_identities"] as EntryArray).values.first() as EntryObject)
            val identities = outgoing.mapIndexed { index, login ->
                if (index == 0) primary else {
                    require(login.host.host.trim().length <= EntryMetadata.MAX_TEXT_CHARS && login.user.trim().length <= EntryMetadata.MAX_TEXT_CHARS)
                    val fields = primary.fields.toMutableMap()
                    fields["id"] = EntryNumber((index + 1).toString()); fields["uuid"] = EntryText(uuid())
                    fields["host"] = EntryText(login.host.host.trim()); fields["port"] = EntryNumber(login.host.port.toString())
                    fields["encryption"] = EntryNumber(login.host.encryption.toString()); fields["user"] = EntryText(login.user.trim())
                    fields["password"] = EntryText(login.password); fields["primary"] = EntryBoolean(false)
                    EntryObject(fields)
                }
            }
            EntryDraftCodec().email(account.json(), EntryArray(identities).json(), emptyList(), "Default", now).json
                ?.removePrefix("[")?.removeSuffix("]") ?: throw IllegalArgumentException()
        }
        val document = records.joinToString(",", "[", "]")
        val checked = EntryDocumentCodec().decode(document).document ?: throw IllegalArgumentException()
        checked.destroy()
        EntryMutationResult(document, null)
    } catch (_: IllegalArgumentException) { EntryMutationResult(null, EntryMutationFailure.INVALID_DOCUMENT) }

    private fun legacy(fields: CredentialFields): String? {
        fun value(name: String): String = fields.names.indexOfFirst { it.trim().equals(name, true) }.let { if (it < 0) "" else fields.values[it] }
        val origin = value("url").ifEmpty { value("hostname") }
        return origin.takeIf { raw -> listOf("imap://", "pop://", "pop3://", "smtp://", "mailbox://").any { raw.startsWith(it, true) } }
    }
    fun isExportable(document: String): Boolean {
        val parsed = EntryDocumentCodec().decode(document).document ?: return false
        return try { parsed.entries.any { record ->
            if (record.parameters.kind == EntryRecordKind.EMAIL) true
            else if (record.parameters.kind == EntryRecordKind.PASSWORD) {
                val bytes = InterchangeEncoding.unbase32((record.field("secret") as EntryText).value)
                try { CredentialMaterialCodec().passwordDecode(bytes)?.let { legacy(it) != null } == true } finally { bytes.fill(0) }
            } else false
        } } finally { parsed.destroy() }
    }
    fun exportFile(document: String, uuid: () -> String): ByteArray? {
        val parsed = EntryDocumentCodec().decode(document).document ?: return null
        return try {
            val rows = mutableListOf<List<String>>()
            fun append(material: EntryObject) {
                val account = material["fairmail_account"] as EntryObject
                fun text(obj: EntryObject, key: String) = (obj[key] as? EntryText)?.value.orEmpty()
                fun port(obj: EntryObject, fallback: String) = (obj["port"] as? EntryNumber)?.decimal ?: fallback
                val scheme = if ((account["protocol"] as? EntryNumber)?.decimal == "1") "pop" else "imap"
                rows.add(listOf("$scheme://${text(account, "host")}:${port(account, "993")}", text(account, "user"), text(account, "password"), "Incoming (${scheme.uppercase()})", "", "{${uuid()}}", "0", "0", "0"))
                val identities = (material["fairmail_identities"] as? EntryArray)?.values ?: listOf(material["fairmail_identity"]!!)
                for (value in identities) {
                    val id = value as EntryObject
                    rows.add(listOf("smtp://${text(id, "host")}:${port(id, "465")}", text(id, "user"), text(id, "password"), "Outgoing (SMTP)", "", "{${uuid()}}", "0", "0", "0"))
                }
            }
            for (record in parsed.entries) {
                if (record.parameters.kind !in listOf(EntryRecordKind.EMAIL, EntryRecordKind.PASSWORD)) continue
                val bytes = InterchangeEncoding.unbase32((record.field("secret") as EntryText).value)
                try {
                    if (record.parameters.kind == EntryRecordKind.EMAIL) {
                        require(CredentialMaterialCodec().emailValid(bytes))
                        append(EntryJsonText.parse(bytes.decodeToString(throwOnInvalidSequence = true)) as EntryObject)
                    } else {
                        val fields = CredentialMaterialCodec().passwordDecode(bytes) ?: continue
                        val origin = legacy(fields) ?: continue
                        fun value(key: String) = fields.names.indexOfFirst { it.trim().equals(key, true) }.let { if (it < 0) "" else fields.values[it] }
                        val csv = ThunderbirdCsvCodec.exportCsv(listOf("url", "username", "password"), listOf(listOf(origin, value("username"), value("password"))))
                        val imported = try { importFile(csv, 0, uuid).json ?: throw IllegalArgumentException() } finally { csv.fill(0) }
                        val output = FairEmailBackupCodec().exportPlain(imported) ?: throw IllegalArgumentException()
                        try {
                            val accounts = (EntryJsonText.parse(output.decodeToString()) as EntryObject)["accounts"] as EntryArray
                            for (account in accounts.values) {
                                val obj = account as EntryObject
                                append(EntryObject(mapOf("fairmail_account" to obj, "fairmail_identities" to obj["identities"]!!)))
                            }
                        } finally { output.fill(0) }
                    }
                } finally { bytes.fill(0) }
            }
            require(rows.isNotEmpty())
            ThunderbirdCsvCodec.exportCsv(ThunderbirdCsvCodec.EXPORT_COLUMNS, rows)
        } catch (_: IllegalArgumentException) { null }
          catch (_: ClassCastException) { null }
        finally { parsed.destroy() }
    }
}
