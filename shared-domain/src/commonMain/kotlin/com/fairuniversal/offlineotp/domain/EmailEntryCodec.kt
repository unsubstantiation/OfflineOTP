package com.fairuniversal.offlineotp.domain

/** Typed form values are credential-bearing; never include their contents in diagnostics. */
class EmailFieldDraft(val name: String, val value: String, val kind: String) {
    override fun toString() = "EmailFieldDraft(redacted)"
}
class EmailIdentityDraft(fields: List<EmailFieldDraft>) {
    val fields = fields.toList()
    override fun toString() = "EmailIdentityDraft(redacted)"
}

class EmailConnectionDraft(val host: String, val port: String, val encryption: Int, val username: String, val authentication: String?) {
    override fun toString() = "EmailConnectionDraft(redacted)"
}
class EmailSenderDraft(val name: String, val address: String) {
    override fun toString() = "EmailSenderDraft(redacted)"
}
class EmailAddedIdentityDraft(val sender: EmailSenderDraft, val connection: EmailConnectionDraft, val password: String, val uuid: String) {
    override fun toString() = "EmailAddedIdentityDraft(redacted)"
}

class EmailAccountDraftResult internal constructor(val materialJson: String?, val error: EntryMutationFailure?) {
    override fun toString() = "EmailAccountDraftResult(redacted)"
}

/** Email edits preserve complete records and opaque account/identity fields. No clocks or UI types. */
class EmailEntryCodec {
    /** Manual account defaults and legacy primary-identity edits. UUIDs are supplied by the native entropy port. */
    fun manualAccount(existingDocument: String?, draft: Map<String, String>, accountUuid: String,
        identityUuid: String): EmailAccountDraftResult = try {
        require(draft.size <= 256 && accountUuid.isNotEmpty() && identityUuid.isNotEmpty())
        require(accountUuid.length <= 128 && identityUuid.length <= 128)
        var oldAccount: Map<String, EntryValue> = emptyMap()
        var oldIdentities: List<EntryValue> = emptyList()
        if (existingDocument != null) {
            val parsed = EntryDocumentCodec().decode(existingDocument).document ?: throw IllegalArgumentException()
            try {
                require(parsed.entries.size == 1 && parsed.entries.single().parameters.kind == EntryRecordKind.EMAIL)
                val bytes = InterchangeEncoding.unbase32((parsed.entries.single().field("secret") as EntryText).value)
                val root = try { EntryJsonText.parse(bytes.decodeToString(throwOnInvalidSequence = true)) as EntryObject }
                    finally { bytes.fill(0) }
                oldAccount = (root["fairmail_account"] as EntryObject).fields
                oldIdentities = (root["fairmail_identities"] as? EntryArray)?.values
                    ?: listOf(root["fairmail_identity"] ?: throw IllegalArgumentException())
            } finally { parsed.destroy() }
        }
        fun text(key: String) = draft[key].orEmpty()
        fun clean(key: String): String = text(key).trim().also { require(it.length <= 1024) }
        fun number(key: String, fallback: String? = null): Int = (draft[key] ?: fallback)?.trim()?.toIntOrNull() ?: throw IllegalArgumentException()
        fun mode(key: String) = draft[key]?.toIntOrNull() ?: 0
        val name = clean("name"); val address = clean("address")
        val incoming = text("inPass").ifEmpty { (oldAccount["password"] as? EntryText)?.value.orEmpty() }
        val outgoing = text("outPass").ifEmpty { ((oldIdentities.firstOrNull() as? EntryObject)?.get("password") as? EntryText)?.value.orEmpty() }
        val account = oldAccount.toMutableMap()
        fun putAccount(key: String, value: EntryValue) { account[key] = value }
        for ((key, value) in mapOf("id" to 1, "order" to 0, "protocol" to mode("inProto"), "port" to number("inPort"),
            "encryption" to mode("inEnc"), "auth_type" to number("inAuth", "1"), "poll_interval" to 15)) putAccount(key, EntryNumber(value.toString()))
        for ((key, value) in mapOf("uuid" to accountUuid, "host" to clean("inHost"), "user" to clean("inUser"),
            "password" to incoming, "name" to name)) putAccount(key, EntryText(value))
        for (key in listOf("synchronize", "primary", "notify", "browse", "leave_on_server", "leave_deleted", "leave_on_device", "auto_seen", "partial_fetch")) putAccount(key, EntryBoolean(true))
        for (key in listOf("insecure", "ondemand", "poll_exempted", "client_delete", "keep_alive_noop", "raw_fetch", "ignore_size", "use_date", "use_received", "unicode")) putAccount(key, EntryBoolean(false))
        putAccount("folders", EntryArray(emptyList()))
        val primary = ((oldIdentities.firstOrNull() as? EntryObject)?.fields ?: emptyMap()).toMutableMap()
        for ((key, value) in mapOf("id" to 1, "port" to number("outPort"), "encryption" to mode("outEnc"), "auth_type" to number("outAuth", "1"), "sensitivity" to 0)) primary[key] = EntryNumber(value.toString())
        for ((key, value) in mapOf("uuid" to identityUuid, "name" to name, "email" to address, "display" to "", "host" to clean("outHost"), "user" to clean("outUser"), "password" to outgoing)) primary[key] = EntryText(value)
        for (key in listOf("login", "use_ip", "synchronize", "primary", "self")) primary[key] = EntryBoolean(true)
        for (key in listOf("insecure", "sender_extra", "sender_extra_name", "reply_extra_name", "unicode", "octetmime", "sign_default", "encrypt_default")) primary[key] = EntryBoolean(false)
        val identities = listOf(EntryObject(primary)) + oldIdentities.drop(1)
        val encoded = material(EntryObject(account), EntryArray(identities))
        val bytes = InterchangeEncoding.unbase32(encoded)
        try { EmailAccountDraftResult(bytes.decodeToString(throwOnInvalidSequence = true), null) }
        finally { bytes.fill(0) }
    } catch (_: IllegalArgumentException) { EmailAccountDraftResult(null, EntryMutationFailure.INVALID_DOCUMENT) }
      catch (_: ClassCastException) { EmailAccountDraftResult(null, EntryMutationFailure.INVALID_DOCUMENT) }

    /** Parse native form DTOs here rather than making the platform JSON parser authoritative. */
    fun editFields(document: String, account: List<EmailFieldDraft>, identities: List<EmailIdentityDraft>,
        issuer: String, label: String, hiddenLabel: String, tags: List<String>, thumbnail: String): EntryMutationResult = try {
        require(identities.size in 1..128)
        val accountJson = formObject(account).json()
        val identitiesJson = EntryArray(identities.map { formObject(it.fields) }).json()
        edit(document, accountJson, identitiesJson, issuer, label, hiddenLabel, tags, thumbnail)
    } catch (_: IllegalArgumentException) { bad() }

    private fun formObject(fields: List<EmailFieldDraft>): EntryObject {
        // The complete material is capped at 128 KiB as well. Bound work before parsing fragments.
        require(fields.size <= 32768)
        var size = 0L
        val result = linkedMapOf<String, EntryValue>()
        for (field in fields) {
            size += EntryDocumentCodec.utf8Size(field.name) + EntryDocumentCodec.utf8Size(field.value)
            require(size <= 128 * 1024)
            val value = if (field.kind == "TEXT") EntryText(field.value) else EntryJsonText.parse(field.value)
            require(when (field.kind) {
                "TEXT" -> value is EntryText
                "NUMBER" -> value is EntryNumber
                "BOOLEAN" -> field.value in listOf("true", "false") && value is EntryBoolean
                "OBJECT" -> value is EntryObject
                "ARRAY" -> value is EntryArray
                "NULL" -> field.value == "null" && value === EntryNull
                else -> false
            })
            result[field.name] = value
        }
        return EntryObject(result)
    }

    fun edit(document: String, accountJson: String, identitiesJson: String, issuer: String, label: String,
        hiddenLabel: String, tags: List<String>, thumbnail: String): EntryMutationResult = change(document) { fields, _ ->
        require(listOf(issuer, label, hiddenLabel, thumbnail).all { it.length <= EntryMetadata.MAX_TEXT_CHARS })
        require(accountJson.length <= 128 * 1024 && identitiesJson.length <= 128 * 1024)
        val account = EntryJsonText.parse(accountJson) as? EntryObject ?: throw IllegalArgumentException()
        val identities = EntryJsonText.parse(identitiesJson) as? EntryArray ?: throw IllegalArgumentException()
        fields["secret"] = EntryText(material(account, identities))
        fields["issuer"] = EntryText(issuer); fields["label"] = EntryText(label)
        if (hiddenLabel.isEmpty()) fields.remove("hidden_label") else fields["hidden_label"] = EntryText(hiddenLabel)
        fields["tags"] = EntryArray(EntryDraftCodec().cleanedTags(tags).map { EntryText(it) })
        fields["thumbnail"] = EntryText(thumbnail.ifEmpty { "Default" })
    }

    /** Blank inputs retain the stored password/token; outgoing positions must match exactly. */
    fun passwords(document: String, incoming: String, outgoing: List<String>): EntryMutationResult = change(document) { fields, record ->
        require(incoming.length <= 16384 && outgoing.all { it.length <= 16384 })
        val bytes = InterchangeEncoding.unbase32((record.field("secret") as EntryText).value)
        val root = try { EntryJsonText.parse(bytes.decodeToString(throwOnInvalidSequence = true)) as EntryObject }
            finally { bytes.fill(0) }
        val account = (root["fairmail_account"] as EntryObject).fields.toMutableMap()
        val identities = (root["fairmail_identities"] as? EntryArray)?.values
            ?: listOf(root["fairmail_identity"] ?: throw IllegalArgumentException())
        require(outgoing.size == identities.size && outgoing.size in 1..128)
        if (incoming.isNotEmpty()) account["password"] = EntryText(incoming)
        val updated = identities.mapIndexed { index, value ->
            val identity = (value as EntryObject).fields.toMutableMap()
            if (outgoing[index].isNotEmpty()) identity["password"] = EntryText(outgoing[index])
            EntryObject(identity)
        }
        fields["secret"] = EntryText(material(EntryObject(account), EntryArray(updated)))
    }

    fun settings(document: String, protocolMode: Int, incoming: EmailConnectionDraft, outgoing: List<EmailConnectionDraft>,
        senders: List<EmailSenderDraft>?, accountName: String?, removed: List<Int>, primary: Int?,
        added: List<EmailAddedIdentityDraft>): EntryMutationResult = change(document) { fields, record ->
        require(protocolMode in 0..1)
        val bytes = InterchangeEncoding.unbase32((record.field("secret") as EntryText).value)
        val root = try { EntryJsonText.parse(bytes.decodeToString(throwOnInvalidSequence = true)) as EntryObject }
            finally { bytes.fill(0) }
        val account = (root["fairmail_account"] as EntryObject).fields.toMutableMap()
        val identities = ((root["fairmail_identities"] as? EntryArray)?.values
            ?: listOf(root["fairmail_identity"] ?: throw IllegalArgumentException())).map { (it as EntryObject).fields.toMutableMap() }
        require(outgoing.size == identities.size && (senders == null || senders.size == identities.size))
        val removals = removed.toSet()
        require(added.size <= 16)
        if (primary != null) {
            require(primary in 0 until identities.size + added.size && primary !in removals)
            require(removals.all { it in identities.indices && it != primary })
        } else require(removals.all { it > 0 && it in identities.indices && (identities[it]["primary"] as? EntryBoolean)?.value != true })
        val surviving = identities.size - removals.size + added.size
        require(surviving >= 1 && (added.isEmpty() || surviving <= 16))
        if (accountName != null) {
            require(accountName.length <= 1024 && accountName.isNotBlank() && accountName.none(::control))
            if (accountName != (account["name"] as? EntryText)?.value.orEmpty()) account["name"] = EntryText(accountName.trim())
        }
        account["protocol"] = EntryNumber(protocolMode.toString())
        if ("pop" in account) account["pop"] = EntryBoolean(protocolMode == 1)
        connection(account, incoming)
        if ("starttls" in account) account["starttls"] = EntryBoolean(incoming.encryption == 1)
        for (index in identities.indices) if (index !in removals) {
            connection(identities[index], outgoing[index])
            if ("starttls" in identities[index]) identities[index]["starttls"] = EntryBoolean(outgoing[index].encryption == 1)
            if (senders != null) sender(identities[index], senders[index])
        }
        val maxId = maxOf(0L, identities.mapNotNull { (it["id"] as? EntryNumber)?.decimal?.toLongOrNull() }.maxOrNull() ?: 0L)
        require(maxId <= Long.MAX_VALUE - added.size)
        val extra = added.mapIndexed { index, value ->
            require(value.password.length <= 16384 && value.uuid.isNotEmpty() && value.uuid.length <= 128)
            val item = linkedMapOf<String, EntryValue>(
                "id" to EntryNumber((maxId + index + 1).toString()), "uuid" to EntryText(value.uuid),
                "name" to EntryText(""), "email" to EntryText(""), "display" to EntryText(""),
                "auth_type" to EntryNumber("1"), "password" to EntryText(value.password), "sensitivity" to EntryNumber("0"))
            for (key in listOf("insecure", "primary", "sender_extra", "sender_extra_name", "reply_extra_name", "unicode", "octetmime", "sign_default", "encrypt_default")) item[key] = EntryBoolean(false)
            for (key in listOf("login", "use_ip", "synchronize", "self")) item[key] = EntryBoolean(true)
            (account["id"] as? EntryNumber)?.takeIf { it.decimal.toLongOrNull() != null }?.let { item["account"] = it }
            sender(item, value.sender); connection(item, value.connection)
            item
        }
        val slots = identities.indices.filter { it !in removals }.map { it to identities[it] } + extra.mapIndexed { index, item -> identities.size + index to item }
        val ordered = if (primary == null) slots else {
            for ((slot, item) in slots) item["primary"] = EntryBoolean(slot == primary)
            listOf(slots.first { it.first == primary }) + slots.filter { it.first != primary }
        }
        fields["secret"] = EntryText(material(EntryObject(account), EntryArray(ordered.map { EntryObject(it.second) })))
    }
    private fun control(char: Char): Boolean = char.category in listOf(CharCategory.CONTROL, CharCategory.FORMAT)
    private fun connection(json: MutableMap<String, EntryValue>, value: EmailConnectionDraft) {
        require(value.host.isNotBlank() && value.host.length <= 1024 && value.username.length <= 16384)
        val port = value.port.trim().toIntOrNull() ?: throw IllegalArgumentException()
        require(port in 1..65535 && value.encryption in 0..2)
        value.authentication?.let {
            require(it.length in 1..10 && it.all { char -> char in '0'..'9' })
            json["auth_type"] = EntryNumber(it.toLong().toString())
        }
        json["host"] = EntryText(value.host.trim()); json["port"] = EntryNumber(port.toString())
        json["encryption"] = EntryNumber(value.encryption.toString()); json["user"] = EntryText(value.username.trim())
    }
    private fun sender(json: MutableMap<String, EntryValue>, value: EmailSenderDraft) {
        val address = value.address.trim()
        require(value.name.length <= 1024 && value.address.length <= 1024 && value.name.none(::control))
        require(address.count { it == '@' } == 1 && !address.startsWith('@') && !address.endsWith('@') &&
            address.none { it.isWhitespace() || control(it) })
        if (value.name != (json["name"] as? EntryText)?.value.orEmpty()) json["name"] = EntryText(value.name.trim())
        if (value.address != (json["email"] as? EntryText)?.value.orEmpty()) json["email"] = EntryText(address)
    }

    private fun material(account: EntryObject, identities: EntryArray): String {
        val root = EntryObject(linkedMapOf("fairmail_account" to account, "fairmail_identities" to identities))
        val bytes = root.json().encodeToByteArray(throwOnInvalidSequence = true)
        return try {
            require(CredentialMaterialCodec().emailValid(bytes))
            InterchangeEncoding.base32(bytes)
        } finally { bytes.fill(0) }
    }
    private inline fun change(document: String, operation: (MutableMap<String, EntryValue>, EntryRecord) -> Unit): EntryMutationResult {
        val parsed = EntryDocumentCodec().decode(document).document ?: return bad()
        return try {
            require(parsed.entries.size == 1)
            val record = parsed.entries.single()
            require(record.parameters.kind == EntryRecordKind.EMAIL)
            val fields = record.fields().toMutableMap()
            operation(fields, record)
            val json = "[" + EntryObject(fields).json() + "]"
            val checked = EntryDocumentCodec().decode(json).document ?: return bad()
            checked.destroy()
            EntryMutationResult(json, null)
        } catch (_: IllegalArgumentException) { bad() }
        catch (_: ClassCastException) { bad() }
        finally { parsed.destroy() }
    }
    private fun bad() = EntryMutationResult(null, EntryMutationFailure.INVALID_DOCUMENT)
}
