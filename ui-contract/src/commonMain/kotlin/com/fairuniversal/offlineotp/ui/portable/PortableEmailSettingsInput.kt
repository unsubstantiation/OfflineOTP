package com.fairuniversal.offlineotp.ui.portable

/** Form admission only; the domain codec independently validates the complete record before writing. */
internal object PortableEmailSettingsInput {
    fun merge(initial: PortableEmailSettingsDraft, values: Map<String, String>): PortableEmailSettingsDraft {
        require(initial.outgoing.size in 1..PortableInputBounds.MAX_EMAIL_PASSWORD_IDENTITIES)
        require(initial.identities == null || initial.identities.size == initial.outgoing.size)
        fun text(key: String, fallback: String) = values[key] ?: fallback
        fun number(key: String, fallback: Int) = values[key]?.trim()?.toIntOrNull()
            ?: fallback.also { require(key !in values) }
        fun connection(prefix: String, suffix: String, old: PortableEmailConnectionDraft): PortableEmailConnectionDraft =
            PortableEmailConnectionDraft(text("${prefix}Host$suffix", old.host), text("${prefix}Port$suffix", old.port),
                number("${prefix}Enc$suffix", old.encryption), text("${prefix}User$suffix", old.username),
                values["${prefix}Auth$suffix"] ?: old.authentication)
        val addedCount = number("addedCount", 0)
        require(addedCount in 0..PortableInputBounds.MAX_EMAIL_IDENTITIES)
        val removed = values["removedIndices"].orEmpty().let { raw ->
            if (raw.isBlank()) emptySet() else raw.split(',').map { requireNotNull(it.trim().toIntOrNull()) }.toSet()
        }
        val primary = values["primaryIndex"]?.trim()?.takeIf { it.isNotEmpty() }?.let { requireNotNull(it.toIntOrNull()) }
        val input = initial.copy(protocol = number("protocol", initial.protocol),
            accountName = values["accountName"] ?: initial.accountName,
            incoming = connection("in", "", initial.incoming),
            outgoing = initial.outgoing.mapIndexed { i, old -> connection("out", ":$i", old) },
            identities = initial.identities?.mapIndexed { i, old -> PortableEmailIdentityDraft(
                text("outName:$i", old.name), text("outAddr:$i", old.address)) },
            removedIdentities = removed, primaryIdentityIndex = primary,
            addedIdentities = List(addedCount) { i -> PortableAddedEmailIdentityDraft(
                PortableEmailIdentityDraft(text("addName:$i", ""), text("addAddr:$i", "")),
                connection("add", ":$i", PortableAddedEmailIdentityDraft().connection), text("addPass:$i", "")) })
        require(input.protocol in 0..1)
        require(removed.all { it in initial.outgoing.indices })
        if (primary == null) require(removed.all { it > 0 && it in initial.removableIdentities })
        else require(primary in 0 until initial.outgoing.size + addedCount && primary !in removed)
        val surviving = initial.outgoing.size - removed.size + addedCount
        require(surviving >= 1 && (addedCount == 0 || surviving <= PortableInputBounds.MAX_EMAIL_IDENTITIES))
        input.accountName?.let { require(it.isNotBlank() && it.length <= PortableInputBounds.MAX_TEXT_CHARS && it.none(::control)) }
        validateConnection(input.incoming)
        input.outgoing.forEachIndexed { i, value -> if (i !in removed) validateConnection(value) }
        input.identities?.forEachIndexed { i, value -> if (i !in removed) validateSender(value) }
        input.addedIdentities.forEach {
            validateConnection(it.connection); validateSender(it.identity)
            require(it.password.length <= PortableInputBounds.MAX_EMAIL_CREDENTIAL_CHARS)
        }
        // Refuse stale or fabricated indexed fields, rather than silently discarding a requested edit.
        val bounds = mapOf("outHost" to initial.outgoing.size, "outPort" to initial.outgoing.size,
            "outEnc" to initial.outgoing.size, "outUser" to initial.outgoing.size, "outAuth" to initial.outgoing.size,
            "outName" to (initial.identities?.size ?: 0), "outAddr" to (initial.identities?.size ?: 0)) +
            listOf("addName", "addAddr", "addHost", "addPort", "addEnc", "addUser", "addAuth", "addPass").associateWith { addedCount }
        for ((key, _) in values) if (':' in key && key.substringBefore(':') in bounds) {
            val prefix = key.substringBefore(':')
            require((0 until bounds.getValue(prefix)).any { key == "$prefix:$it" })
        }
        return input
    }
    private fun control(char: Char) = char.category in listOf(CharCategory.CONTROL, CharCategory.FORMAT)
    private fun validateConnection(value: PortableEmailConnectionDraft) {
        require(value.host.isNotBlank() && value.host.length <= PortableInputBounds.MAX_TEXT_CHARS)
        require(value.username.length <= PortableInputBounds.MAX_EMAIL_CREDENTIAL_CHARS)
        require(value.port.trim().toIntOrNull()?.let { it in 1..65535 } == true && value.encryption in 0..2)
        value.authentication?.let { require(it.length in 1..10 && it.all { char -> char in '0'..'9' }) }
    }
    private fun validateSender(value: PortableEmailIdentityDraft) {
        val address = value.address.trim()
        require(value.name.length <= PortableInputBounds.MAX_TEXT_CHARS && value.name.none(::control))
        require(value.address.length <= PortableInputBounds.MAX_TEXT_CHARS && address.count { it == '@' } == 1 &&
            !address.startsWith('@') && !address.endsWith('@') && address.none { it.isWhitespace() || control(it) })
    }
}
