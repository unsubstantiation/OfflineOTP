package com.fairuniversal.offlineotp.domain

class CredentialDetail(val label: String, val value: String, val secret: Boolean) {
    override fun toString() = "CredentialDetail(redacted)"
}
class CredentialCopyChoice(val label: String, val secret: String) {
    override fun toString() = "CredentialCopyChoice(redacted)"
}
class EmailAccountView internal constructor(val accountJson: String, val identitiesJson: List<String>,
    val name: String, val address: String, val accountFields: List<EmailFieldDraft>, val identityFields: List<EmailIdentityDraft>,
    val protocolMode: Int, val incoming: EmailConnectionDraft, val outgoing: List<EmailConnectionDraft>,
    val senders: List<EmailSenderDraft>, val removable: List<Int>, val accountName: String) {
    override fun toString() = "EmailAccountView(redacted)"
}

/** Bounded credential projections shared by live presentation/copy/editor callers.
 * Returned strings are sensitive immutable snapshots, never diagnostic messages.
 */
class CredentialPresentationCodec {
    private inline fun <T> single(document: String, block: (EntryRecord) -> T): T? {
        val parsed = EntryDocumentCodec().decode(document).document ?: return null
        return try { require(parsed.entries.size == 1); block(parsed.entries.single()) }
        catch (_: Exception) { null } finally { parsed.destroy() }
    }
    private fun password(record: EntryRecord): CredentialFields {
        require(record.parameters.kind == EntryRecordKind.PASSWORD)
        val bytes = InterchangeEncoding.unbase32(record.encodedPayload)
        return try { CredentialMaterialCodec().passwordDecode(bytes) ?: throw IllegalArgumentException() }
        finally { bytes.fill(0) }
    }
    fun passwordValues(document: String): Map<String, String> = single(document) { record ->
        val fields = password(record)
        fields.names.indices.associate { fields.names[it].trim().lowercase() to fields.values[it] }
    } ?: emptyMap()
    fun passwordFields(document: String): CredentialFields? = single(document) { password(it) }
    fun browserSupport(document: String): String = single(document) { record ->
        if (record.parameters.kind != EntryRecordKind.PASSWORD) "NOT_PASSWORD"
        else BrowserCsvPolicy().dialect(password(record).names) ?: "FOREIGN"
    } ?: "FOREIGN"
    fun browserCommonEdit(document: String): Boolean = single(document) { BrowserCsvPolicy().commonEdit(password(it).names) } ?: false
    fun agreedDialect(document: String, fallback: String): String {
        val parsed = EntryDocumentCodec().decode(document).document ?: return fallback
        return try {
            val dialects = parsed.entries.mapNotNull { record ->
                if (record.parameters.kind != EntryRecordKind.PASSWORD) null
                else try { BrowserCsvPolicy().dialect(password(record).names) } catch (_: Exception) { null }
            }.distinct()
            dialects.singleOrNull() ?: fallback
        } finally { parsed.destroy() }
    }
    fun browserName(dialect: String): String = when (dialect) { "CHROME" -> "Chrome"; "FIREFOX" -> "Firefox"; "SAFARI" -> "Safari"; else -> "" }
    fun passwordArtworkSeed(issuer: String, url: String, username: String): String = issuer.trim().ifEmpty { url.trim() }.ifEmpty { username.trim().ifEmpty { "Password" } }

    fun email(document: String): EmailAccountView? = single(document) { record -> emailRecord(record) }
    private fun emailRecord(record: EntryRecord): EmailAccountView {
        require(record.parameters.kind == EntryRecordKind.EMAIL)
        val bytes = InterchangeEncoding.unbase32(record.encodedPayload)
        return try { checkNotNull(emailMaterial(bytes.decodeToString(throwOnInvalidSequence = true))) }
        finally { bytes.fill(0) }
    }
    fun emailMaterial(json: String): EmailAccountView? = try {
        require(json.length <= 128 * 1024)
        val bytes = json.encodeToByteArray(throwOnInvalidSequence = true)
        try { require(CredentialMaterialCodec().emailValid(bytes)) } finally { bytes.fill(0) }
        val root = EntryJsonText.parse(json) as EntryObject
        val account = root["fairmail_account"] as EntryObject
        val identities = ((root["fairmail_identities"] as? EntryArray)?.values
            ?: listOf(root["fairmail_identity"] ?: throw IllegalArgumentException())).map { it as EntryObject }
        val address = text(identities.first(), "email"); val accountName = text(account, "name")
        val protocol = integer(account, "protocol") ?: if ((account["pop"] as? EntryBoolean)?.value == true) 1 else 0
        EmailAccountView(account.json(), identities.map { it.json() }, accountName.ifBlank { address }, address,
            fields(account), identities.map { EmailIdentityDraft(fields(it)) }, protocol, connection(account), identities.map { connection(it) },
            identities.map { EmailSenderDraft(text(it, "name"), text(it, "email")) },
            identities.indices.filter { it > 0 && (identities[it]["primary"] as? EntryBoolean)?.value != true }, accountName)
    } catch (_: Exception) { null }
    fun updatedFields(fields: List<EmailFieldDraft>, index: Int, value: String): List<EmailFieldDraft> {
        if (fields.size > 32768 || value.length > 128 * 1024) return fields.toList()
        if (index !in fields.indices) return fields.toList()
        val name = fields[index].name
        return fields.mapIndexed { position, old ->
            val next = when {
                position == index -> value
                name == "protocol" && old.name == "pop" || name == "encryption" && old.name == "starttls" -> if (value == "1") "true" else "false"
                name == "pop" && old.name == "protocol" || name == "starttls" && old.name == "encryption" -> if (value == "true") "1" else "0"
                else -> old.value
            }
            EmailFieldDraft(old.name, next, old.kind)
        }
    }
    fun emailDetails(document: String, revealSecrets: Boolean): List<CredentialDetail> = single(document) { record ->
        emailDetailRows(emailRecord(record), revealSecrets)
    } ?: emptyList()
    private fun emailDetailRows(view: EmailAccountView, revealSecrets: Boolean): List<CredentialDetail> =
        emailPartsDetails(view.accountJson, view.identitiesJson, revealSecrets)
    /** Read-only trusted-model projection; accepts incomplete connection fields without rewriting them. */
    fun emailPartsDetails(accountJson: String, identitiesJson: List<String>, revealSecrets: Boolean): List<CredentialDetail> {
        require(identitiesJson.size in 1..128)
        require(EntryDocumentCodec.utf8Size(accountJson) + identitiesJson.sumOf { EntryDocumentCodec.utf8Size(it) } <= 128 * 1024)
        val account = EntryJsonText.parse(accountJson) as EntryObject
        val identities = identitiesJson.map { EntryJsonText.parse(it) as EntryObject }
        val protocolMode = integer(account, "protocol") ?: if ((account["pop"] as? EntryBoolean)?.value == true) 1 else 0
        val protocol = when (protocolMode) { 0 -> "IMAP"; 1 -> "POP"; else -> "Unknown ($protocolMode)" }
        val rows = mutableListOf(CredentialDetail("Account", text(account, "name"), false), CredentialDetail("Address", text(identities.first(), "email"), false))
        fun connectionRows(title: String, obj: EntryObject) {
            val mode = integer(obj, "encryption") ?: if ((obj["starttls"] as? EntryBoolean)?.value == true) 1 else 0
            val encryption = when (mode) { 0 -> "SSL"; 1 -> "STARTTLS"; 2 -> "None"; else -> "Unknown ($mode)" }
            for ((label, value) in listOf("server" to text(obj, "host"), "port" to (integer(obj, "port") ?: 0).toString(),
                "encryption" to encryption, "authentication" to (integer(obj, "auth_type") ?: 0).toString(), "user name" to text(obj, "user"))) rows.add(CredentialDetail("$title $label", value, false))
            val password = text(obj, "password")
            rows.add(CredentialDetail("$title password", if (password.isEmpty() || revealSecrets) password else "********", true))
        }
        connectionRows("Incoming ($protocol)", account)
        identities.forEachIndexed { index, obj ->
            val title = "Outgoing (SMTP)" + if (index == 0) "" else " #${index + 1}"
            rows.add(CredentialDetail("$title sender name", text(obj, "name"), false))
            rows.add(CredentialDetail("$title sender address", text(obj, "email"), false))
            rows.add(CredentialDetail("$title primary identity", if ((obj["primary"] as? EntryBoolean)?.value == true) "Yes" else "No", false))
            connectionRows(title, obj)
        }
        return rows
    }
    fun accountToCopy(document: String): String = single(document) { record ->
        when (record.parameters.kind) {
            EntryRecordKind.NOTE, EntryRecordKind.PASSWORD_ARCHIVE -> ""
            EntryRecordKind.PASSWORD -> password(record).value("username").ifEmpty { record.metadata.label }
            EntryRecordKind.EMAIL -> emailRecord(record).let { view -> view.address.ifEmpty { text(EntryJsonText.parse(view.accountJson) as EntryObject, "user") }.ifEmpty { record.metadata.label } }
            EntryRecordKind.SSH_KEY -> SshEntryCodec().connection(document)?.username.orEmpty().ifEmpty { record.metadata.label }
            else -> record.metadata.label
        }
    } ?: ""
    fun passwordChoices(document: String): List<CredentialCopyChoice> = single(document) { record ->
        val hidden = record.metadata.hiddenLabel
        fun one(value: String) = value.ifEmpty { hidden }.let { if (it.isEmpty()) emptyList() else listOf(CredentialCopyChoice("Password", it)) }
        when (record.parameters.kind) {
            EntryRecordKind.NOTE, EntryRecordKind.PASSWORD_ARCHIVE -> emptyList()
            EntryRecordKind.PASSWORD -> one(password(record).value("password"))
            EntryRecordKind.SSH_KEY -> one(SshEntryCodec().connection(document)?.password.orEmpty())
            EntryRecordKind.EMAIL -> {
                val email = emailRecord(record); val result = mutableListOf<CredentialCopyChoice>()
                val incoming = text(EntryJsonText.parse(email.accountJson) as EntryObject, "password")
                val outgoing = email.identitiesJson.map { text(EntryJsonText.parse(it) as EntryObject, "password") }
                EmailCopyPolicy.selectors(incoming.isNotEmpty(), outgoing.map { it.isNotEmpty() }).forEach { selector ->
                    result.add(CredentialCopyChoice(EmailCopyPolicy.label(selector, outgoing.size),
                        if (selector == -1) incoming else outgoing[selector]))
                }
                if (hidden.isNotEmpty()) result.add(CredentialCopyChoice("Password", hidden))
                result
            }
            else -> if (hidden.isEmpty()) emptyList() else listOf(CredentialCopyChoice("Password", hidden))
        }
    } ?: emptyList()
    private fun fields(obj: EntryObject): List<EmailFieldDraft> = obj.fields.keys.sorted().map { name ->
        val value = obj.fields.getValue(name)
        val kind = when (value) { is EntryText -> "TEXT"; is EntryNumber -> "NUMBER"; is EntryBoolean -> "BOOLEAN"; is EntryObject -> "OBJECT"; is EntryArray -> "ARRAY"; EntryNull -> "NULL" }
        EmailFieldDraft(name, if (value is EntryText) value.value else value.json(), kind)
    }
    private fun connection(obj: EntryObject) = EmailConnectionDraft(text(obj, "host"), (integer(obj, "port") ?: 0).toString(),
        integer(obj, "encryption") ?: if ((obj["starttls"] as? EntryBoolean)?.value == true) 1 else 0,
        text(obj, "user"), (integer(obj, "auth_type") ?: 0).toString())
    private fun CredentialFields.value(key: String): String = names.indices.firstOrNull { names[it].trim().lowercase() == key }?.let { values[it] }.orEmpty()
    private fun text(obj: EntryObject, name: String) = (obj[name] as? EntryText)?.value.orEmpty()
    private fun integer(obj: EntryObject, name: String) = (obj[name] as? EntryNumber)?.decimal?.toIntOrNull()
}
