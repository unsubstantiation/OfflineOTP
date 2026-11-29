package com.fairuniversal.offlineotp.domain

/** Immutable, validated complete record. Native projections never reconstruct persisted fields.
 * Identity is a sensitive structural key, not a printable identifier or persisted digest.
 * Strings cannot be physically wiped; dropping the snapshot releases its references.
 */
class EntryModelSnapshot internal constructor(record: EntryRecord) {
    val kind = record.parameters.kind.name
    val algorithm = record.parameters.algorithm.name
    val period = record.parameters.period
    val digits = record.parameters.digits
    val counter = record.parameters.counter
    val issuer = record.metadata.issuer
    val label = record.metadata.label
    val hiddenLabel = record.metadata.hiddenLabel
    val lastUsed = record.metadata.lastUsed
    val usedFrequency = record.metadata.usedFrequency
    val detailsVisible = record.metadata.detailsVisible
    private val ownedTags = record.metadata.tags
    val tags: List<String> get() = ownedTags.toList()
    val encodedPayload = record.encodedPayload
    val thumbnail = (record.field("thumbnail") as? EntryText)?.value?.takeIf { it.length <= EntryMetadata.MAX_TEXT_CHARS } ?: "Default"
    val pin = if (kind == "MOTP") (record.field("pin") as? EntryText)?.value.orEmpty() else ""
    private val ssh = if (kind == "SSH_KEY") SshEntryCodec().connection("[${record.json()}]") else null
    val sshHost = ssh?.host
    val sshPort = ssh?.port
    val sshUsername = ssh?.username
    val sshPassword = ssh?.password
    private val extensions = record.extensionFieldsJson()
    val extensionFieldsJson: Map<String, String> get() = extensions.toMap()
    val materialJson = checkNotNull(record.materialJson())
    val recordJson: String
    private val identityKey: String
    init {
        require(CredentialMaterialCodec().validateEncoded(kind, encodedPayload))
        val fields = (EntryJsonText.parse(checkNotNull(record.transferJson())) as EntryObject).fields
        val ordered = linkedMapOf<String, EntryValue>()
        for (key in ORDER) fields[key]?.let { ordered[key] = it }
        for (key in fields.keys.sorted()) if (key !in ordered) ordered[key] = fields.getValue(key)
        recordJson = EntryObject(ordered).json()
        val bytes = payloadBytes()
        try {
            val target = ssh?.identityKey?.map { EntryText(it) }?.let { EntryArray(it) } ?: EntryNull
            identityKey = EntryArray(listOf(EntryText(kind), EntryNumber(period.toString()), EntryNumber(counter.toString()),
                EntryNumber(digits.toString()), EntryText(algorithm), EntryText(InterchangeEncoding.base32(bytes)),
                EntryText(label), EntryText(issuer), EntryText(hiddenLabel), target)).json()
        } finally { bytes.fill(0) }
    }
    /** Caller owns the fresh buffer and must clear it when finished. */
    fun payloadBytes(): ByteArray = InterchangeEncoding.unbase32(encodedPayload)
    fun rawSecretText(): String? {
        val bytes = payloadBytes()
        return try { bytes.decodeToString(throwOnInvalidSequence = true) } catch (_: IllegalArgumentException) { null }
        finally { bytes.fill(0) }
    }
    fun noteText(): String? = if (kind == "NOTE") rawSecretText() else null
    fun sameAccount(other: EntryModelSnapshot): Boolean = identityKey == other.identityKey
    override fun equals(other: Any?): Boolean = other is EntryModelSnapshot && sameAccount(other)
    fun accountHash(): Int = identityKey.hashCode()
    override fun hashCode(): Int = accountHash()
    override fun toString() = "EntryModelSnapshot(redacted)"
    companion object {
        private val ORDER = listOf("secret", "issuer", "label", "digits", "type", "algorithm", "thumbnail", "last_used",
            "used_frequency", "period", "counter", "pin", "tags", "hidden_label", "details_visible", "ssh_host", "ssh_port", "ssh_username", "ssh_password")
    }
}
class EntryModelsResult internal constructor(models: List<EntryModelSnapshot>?, val error: EntryDocumentError?) {
    private val owned = models?.toList()
    val models: List<EntryModelSnapshot>? get() = owned?.toList()
    override fun toString() = "EntryModelsResult(redacted)"
}

/** Authoritative native model boundary: all-or-nothing material validation and lossless encoding. */
class EntryModelCodec {
    fun decode(text: String): EntryModelsResult {
        val result = EntryDocumentCodec().decode(text)
        val document = result.document ?: return EntryModelsResult(null, result.error)
        return try {
            val models = document.entries.map { EntryModelSnapshot(it) }
            if (encodedSize(models) > EntryDocumentCodec.MAX_BYTES) EntryModelsResult(null, EntryDocumentError.TOO_LARGE)
            else EntryModelsResult(models, null)
        }
        catch (_: IllegalArgumentException) { EntryModelsResult(null, EntryDocumentError.INVALID_ENTRY) }
        finally { document.destroy() }
    }
    /** Explicit immutable field replacement. Unedited JSON lexemes never pass through platform numbers. */
    fun replacingField(record: String, name: String, valueJson: String?): EntryModelSnapshot? = try {
        require(name.isNotEmpty() && name.length <= EntryMetadata.MAX_TEXT_CHARS)
        require(valueJson == null || valueJson.length <= EntryDocumentCodec.MAX_BYTES)
        val original = decode("[$record]").models?.singleOrNull()
        if (original == null) null else {
            val fields = (EntryJsonText.parse(original.recordJson) as EntryObject).fields.toMutableMap()
            if (valueJson == null) fields.remove(name) else fields[name] = EntryJsonText.parse(valueJson)
            decode("[${EntryObject(fields).json()}]").models?.singleOrNull()
        }
    } catch (_: IllegalArgumentException) { null }
    /** Accept only single-record snapshots. Enforce aggregate bounds before concatenation. */
    fun encodeRecords(records: List<String>): String? {
        if (records.size > EntryDocumentCodec.MAX_ENTRIES) return null
        var size = 2L
        for ((index, record) in records.withIndex()) {
            size += EntryDocumentCodec.utf8Size(record) + if (index == 0) 0 else 1
            if (size > EntryDocumentCodec.MAX_BYTES) return null
        }
        val models = ArrayList<EntryModelSnapshot>()
        for (record in records) {
            val decoded = decode("[$record]").models ?: return null
            if (decoded.size != 1) return null
            models.add(decoded.single())
        }
        if (encodedSize(models) > EntryDocumentCodec.MAX_BYTES) return null
        return models.joinToString(",", "[", "]") { it.recordJson }
    }
    private fun encodedSize(models: List<EntryModelSnapshot>): Long {
        var size = 2L
        for ((index, model) in models.withIndex()) size += EntryDocumentCodec.utf8Size(model.recordJson) + if (index == 0) 0 else 1
        return size
    }
}
