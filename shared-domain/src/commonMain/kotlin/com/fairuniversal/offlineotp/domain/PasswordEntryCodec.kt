package com.fairuniversal.offlineotp.domain

enum class PasswordEntryFailure { INVALID_DOCUMENT, INVALID_FIELDS, EMPTY_PASSWORD, MISSING_IDENTITY }
class PasswordEntryResult internal constructor(val json: String?, val error: PasswordEntryFailure?) {
    override fun toString() = "PasswordEntryResult(redacted)"
}

/** Complete password-entry candidates. UI supplies artwork resolution, never material framing.
 * Column names/order and untouched values remain verbatim, including foreign credential schemas.
 */
class PasswordEntryCodec {
    fun create(issuer: String, url: String, username: String, password: String, note: String,
        tags: List<String>, thumbnail: String, now: Long): PasswordEntryResult = checked {
        if (password.isEmpty()) reject(PasswordEntryFailure.EMPTY_PASSWORD)
        val name = issuer.trim().ifEmpty { url.trim() }
        val label = username.trim().ifEmpty { "Password" }
        if (issuer.isBlank() && url.isBlank() && username.isBlank()) reject(PasswordEntryFailure.MISSING_IDENTITY)
        require(issuer.trim().length <= EntryMetadata.MAX_TEXT_CHARS)
        for (value in listOf(url, username, password, note)) validateFormValue(value)
        val encoded = encode(listOf("name", "url", "username", "password", "note"), listOf(name, url, username, password, note))
        output(linkedMapOf("secret" to EntryText(encoded), "issuer" to EntryText(name), "label" to EntryText(label),
            "digits" to EntryNumber("6"), "type" to EntryText("PASSWORD"), "algorithm" to EntryText("SHA1"),
            "thumbnail" to EntryText(thumbnail), "last_used" to EntryNumber(now.toString()),
            "used_frequency" to EntryNumber("0"),
            "tags" to EntryArray(EntryDraftCodec().cleanedTags(tags).map { EntryText(it) })))
    }

    /** Parse browser exports or retain arbitrary archive bytes without interpreting their contents.
     * Input bytes remain caller-owned. Every row and the aggregate document must pass vault bounds.
     */
    fun importFile(filename: String, bytes: ByteArray, archive: Boolean, now: Long): PasswordEntryResult = checked {
        fun record(kind: String, label: String, issuer: String, encoded: String): String = output(linkedMapOf(
            "secret" to EntryText(encoded), "issuer" to EntryText(issuer), "label" to EntryText(label),
            "digits" to EntryNumber("6"), "type" to EntryText(kind), "algorithm" to EntryText("SHA1"),
            "thumbnail" to EntryText("Default"), "last_used" to EntryNumber(now.toString()),
            "used_frequency" to EntryNumber("0"), "tags" to EntryArray(emptyList())))
        if (archive) {
            require(bytes.isNotEmpty() && bytes.size <= 4 * 1024 * 1024)
            record("PASSWORD_ARCHIVE", filename.ifBlank { "passwords.csv" }, "", InterchangeEncoding.base32(bytes))
        } else {
            val table = BrowserCsvCodec.parse(bytes) as? BrowserCsvCodec.Result.Success
                ?: reject(PasswordEntryFailure.INVALID_FIELDS)
            val normalized = table.columns.map(::normalize)
            val records = table.rows.map { row ->
                val values = (0 until row.size).map { row.valueAt(it) }
                fun value(key: String) = normalized.indexOf(key).takeIf { it >= 0 }?.let { values[it] }.orEmpty()
                val issuer = when {
                    value("name").isNotBlank() -> value("name")
                    value("title").isNotBlank() -> value("title")
                    else -> value("url")
                }
                val label = value("username").ifBlank { "Password" }
                record("PASSWORD", label, issuer, encode(table.columns, values)).removePrefix("[").removeSuffix("]")
            }
            val json = records.joinToString(",", "[", "]")
            val validated = EntryDocumentCodec().decode(json).document ?: reject(PasswordEntryFailure.INVALID_FIELDS)
            validated.destroy()
            json
        }
    }

    /** UI form keys match the shared surface. Blank password inputs retain existing secrets on edits.
     * Browser common fields and extra-column positions are intentionally distinct from foreign rows.
     */
    fun edit(document: String, draft: Map<String, String>, tags: List<String>, thumbnail: String?): PasswordEntryResult = checked {
        require(draft.size <= 256)
        val parsed = EntryDocumentCodec().decode(document).document ?: reject(PasswordEntryFailure.INVALID_DOCUMENT)
        try {
            if (parsed.entries.size != 1) reject(PasswordEntryFailure.INVALID_DOCUMENT)
            val source = parsed.entries.single()
            require(source.parameters.kind in listOf(EntryRecordKind.PASSWORD, EntryRecordKind.PASSWORD_ARCHIVE))
            val fields = source.fields().toMutableMap()
            if (source.parameters.kind == EntryRecordKind.PASSWORD_ARCHIVE) {
                fields["issuer"] = EntryText(draft["issuer"] ?: source.metadata.issuer)
                fields["label"] = EntryText(draft["label"].orEmpty().ifEmpty { source.metadata.label })
            } else {
                val bytes = InterchangeEncoding.unbase32((source.field("secret") as EntryText).value)
                val material = try { CredentialMaterialCodec().passwordDecode(bytes) ?: reject(PasswordEntryFailure.INVALID_FIELDS) }
                    finally { bytes.fill(0) }
                val names = material.names
                val values = material.values.toMutableList()
                if (BrowserCsvPolicy().commonEdit(names)) {
                    val url = draft["url"].orEmpty(); val user = draft["username"].orEmpty(); val password = draft["password"].orEmpty()
                    for (value in listOf(url, user, password)) validateFormValue(value)
                    for (i in names.indices) when (normalize(names[i])) {
                        "url" -> values[i] = url
                        "username" -> values[i] = user
                        "password" -> if (password.isNotEmpty()) values[i] = password
                    }
                    fun value(key: String) = names.indices.firstOrNull { normalize(names[it]) == key }?.let { values[it] }.orEmpty()
                    if (value("password").isEmpty()) reject(PasswordEntryFailure.EMPTY_PASSWORD)
                    // Legacy common edits derive display metadata before applying extra columns.
                    var issuer = value("name").ifEmpty { value("title").ifEmpty { value("url") } }
                    fields["label"] = EntryText(value("username").ifEmpty { "Password" })
                    var extra = 0
                    var changed = false
                    for (i in names.indices) if (normalize(names[i]) !in listOf("url", "username", "password")) {
                        val next = draft["pwColVal:${extra++}"] ?: values[i]
                        if (next != values[i]) changed = true
                        values[i] = next
                    }
                    if (changed) {
                        fun exact(key: String) = names.indices.firstOrNull { names[it].lowercase() == key }?.let { values[it] }.orEmpty()
                        issuer = exact("name").ifEmpty { exact("title").ifEmpty { exact("url") } }
                    }
                    fields["issuer"] = EntryText(issuer)
                } else {
                    val passwords = setOf("password", "pass", "login_password", "passphrase", "pwd", "secret")
                    for (i in names.indices) {
                        val typed = draft["pwColVal:$i"].orEmpty()
                        if (normalize(names[i]) !in passwords || typed.isNotEmpty()) values[i] = typed
                    }
                    val secretIndex = names.indices.lastOrNull { normalize(names[it]) in passwords }
                    if (if (secretIndex != null) values[secretIndex].isEmpty() else values.none { it.isNotEmpty() })
                        reject(PasswordEntryFailure.EMPTY_PASSWORD)
                    fields["issuer"] = EntryText(draft["issuer"] ?: source.metadata.issuer)
                    fields["label"] = EntryText(draft["label"].orEmpty().ifEmpty { source.metadata.label })
                }
                fields["secret"] = EntryText(encode(names, values))
            }
            fields["tags"] = EntryArray(tags.map { EntryText(it) }) // already parsed editor tags; no extra deduplication
            if (thumbnail != null) fields["thumbnail"] = EntryText(thumbnail)
            output(fields)
        } finally { parsed.destroy() }
    }
    /** Export admitted browser records only. Same-dialect headers retain all original columns. */
    fun exportCsv(document: String, dialect: String): ByteArray? {
        val parsed = EntryDocumentCodec().decode(document).document ?: return null
        return try {
            require(parsed.entries.isNotEmpty())
            val policy = BrowserCsvPolicy()
            val canonical = policy.header(dialect)
            require(canonical.isNotEmpty())
            val materials = parsed.entries.map { record ->
                require(record.parameters.kind == EntryRecordKind.PASSWORD)
                val bytes = InterchangeEncoding.unbase32((record.field("secret") as EntryText).value)
                val material = try { CredentialMaterialCodec().passwordDecode(bytes) ?: throw IllegalArgumentException() }
                    finally { bytes.fill(0) }
                require(policy.dialect(material.names) != null)
                material
            }
            val first = materials.first()
            val same = materials.all { it.names.map(::normalize) == first.names.map(::normalize) }
            val columns = if (same && policy.dialect(first.names) == dialect) first.names else canonical
            fun cell(column: String, material: CredentialFields): String {
                fun value(name: String) = material.names.indices.firstOrNull { normalize(material.names[it]) == normalize(name) }
                    ?.let { material.values[it] }.orEmpty()
                val direct = value(column)
                if (direct.isNotEmpty()) return direct
                return when (normalize(column)) {
                    "name", "title" -> value("name").ifEmpty { value("title") }
                    "note", "notes" -> value("note").ifEmpty { value("notes") }
                    "url" -> value("origin").ifEmpty { value("login_uri") }
                    "username", "user" -> value("user").ifEmpty { value("login_username") }
                    "password", "pass" -> value("login_password").ifEmpty { value("pass") }
                    else -> ""
                }
            }
            ThunderbirdCsvCodec.exportCsv(columns, materials.map { material -> columns.map { cell(it, material) } })
        } catch (_: IllegalArgumentException) { null }
        finally { parsed.destroy() }
    }

    private fun normalize(value: String) = value.trim().lowercase()
    private fun validateFormValue(value: String) { require(value.length <= BrowserCsvCodec.MAX_FIELD_CHARS && '\u0000' !in value) }
    private fun encode(names: List<String>, values: List<String>): String {
        require(names.none { '\u0000' in it } && values.none { '\u0000' in it })
        val bytes = CredentialMaterialCodec().passwordEncode(names, values) ?: reject(PasswordEntryFailure.INVALID_FIELDS)
        return try { InterchangeEncoding.base32(bytes) } finally { bytes.fill(0) }
    }
    private fun output(fields: Map<String, EntryValue>): String {
        val json = "[" + EntryObject(fields).json() + "]"
        val checked = EntryDocumentCodec().decode(json).document ?: reject(PasswordEntryFailure.INVALID_FIELDS)
        checked.destroy()
        return json
    }
    private class Rejected(val failure: PasswordEntryFailure) : IllegalArgumentException()
    private fun reject(failure: PasswordEntryFailure): Nothing = throw Rejected(failure)
    private inline fun checked(block: () -> String): PasswordEntryResult = try { PasswordEntryResult(block(), null) }
        catch (error: Rejected) { PasswordEntryResult(null, error.failure) }
        catch (_: IllegalArgumentException) { PasswordEntryResult(null, PasswordEntryFailure.INVALID_FIELDS) }
}
