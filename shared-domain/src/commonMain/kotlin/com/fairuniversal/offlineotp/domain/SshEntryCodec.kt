package com.fairuniversal.offlineotp.domain

/** Seed-free target projection. The password is never part of the identity or summary. */
class SshDestination internal constructor(val host: String, val port: Int, val username: String, val password: String) {
    val summary: String? get() = if (host.isEmpty()) null else {
        val target = if (port == 0 || port == 22) host else "$host:$port"
        if (username.isEmpty()) target else "$username@$target"
    }
    val identityKey: List<String> get() = listOf(host, port.toString(), username)
    override fun toString() = "SshDestination(redacted)"
}

/** Shared SSH connection rules, used by forms, document validation and native display callers. */
class SshEntryCodec {
    fun parsePort(raw: String): Int? {
        val value = raw.trim()
        if (value.isEmpty()) return 0
        if (value.any { it !in '0'..'9' }) return null
        return value.toIntOrNull()?.takeIf { it in 1..65535 }
    }
    /** Null denotes an unset target; invalid targets throw only within common code. */
    fun destination(host: String, port: Int, username: String, password: String): SshDestination? {
        val h = host.trim(); val u = username.trim()
        // Whitespace alone is a space typed by accident, not a password.
        val p = if (password.isBlank()) "" else password
        require(h.length <= MAX_HOST_CHARS && u.length <= MAX_USERNAME_CHARS && p.length <= MAX_PASSWORD_CHARS)
        require((h + u).none { it.isWhitespace() || it.isISOControl() } && p.none { it.isISOControl() })
        require(port == 0 || port in 1..65535)
        return if (h.isEmpty() && port == 0 && u.isEmpty() && p.isEmpty()) null else SshDestination(h, port, u, p)
    }
    private fun fromRecord(record: EntryRecord): SshDestination? {
        require(record.parameters.kind == EntryRecordKind.SSH_KEY)
        fun text(name: String) = (record.field(name) as? EntryText)?.value ?: ""
        val port = storedPort(record.field("ssh_port"))
        return destination(text("ssh_host"), port, text("ssh_username"), text("ssh_password"))
    }
    internal fun validateFields(fields: EntryObject) {
        fun text(name: String): String = fields[name]?.let { (it as? EntryText)?.value ?: throw IllegalArgumentException() } ?: ""
        val port = storedPort(fields["ssh_port"])
        destination(text("ssh_host"), port, text("ssh_username"), text("ssh_password"))
    }
    private fun storedPort(value: EntryValue?): Int {
        if (value == null) return 0
        val text = when (value) { is EntryNumber -> value.decimal; is EntryText -> value.value; else -> throw IllegalArgumentException() }
        require(text.isNotEmpty() && text.all { it in '0'..'9' })
        return text.toIntOrNull()?.takeIf { it in 1..65535 } ?: throw IllegalArgumentException()
    }
    private inline fun <T> single(document: String, block: (EntryRecord) -> T): T? {
        val decoded = EntryDocumentCodec().decode(document).document ?: return null
        return try {
            require(decoded.entries.size == 1)
            block(decoded.entries.single())
        } catch (_: IllegalArgumentException) { null } finally { decoded.destroy() }
    }
    fun connection(document: String): SshDestination? = single(document) { fromRecord(it) }
    /** Empty list is an unset target; null means an invalid document. No secret identity fields. */
    fun identity(document: String): List<String>? = single(document) { fromRecord(it)?.identityKey ?: emptyList() }
    fun keys(document: String): CredentialFields? = single(document) { record ->
        require(record.parameters.kind == EntryRecordKind.SSH_KEY)
        val bytes = InterchangeEncoding.unbase32(record.encodedPayload)
        try { CredentialMaterialCodec().sshDecode(bytes) } finally { bytes.fill(0) }
    }

    companion object {
        const val MAX_HOST_CHARS = 255
        const val MAX_USERNAME_CHARS = 128
        const val MAX_PASSWORD_CHARS = 256
    }
}
