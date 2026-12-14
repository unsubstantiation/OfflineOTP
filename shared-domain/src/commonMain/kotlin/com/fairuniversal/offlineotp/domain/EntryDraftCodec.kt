package com.fairuniversal.offlineotp.domain

/** No submitted text or secret-bearing exception messages cross the UI error boundary. */
enum class EntryDraftFailure {
    KIND_NOT_OFFERABLE, INVALID_SECRET, INVALID_PARAMETERS, DIGITS_NOT_A_NUMBER,
    PERIOD_NOT_A_NUMBER, COUNTER_NOT_A_NUMBER, TITLE_REQUIRED, SSH_KEY_REQUIRED,
    INVALID_SSH_PORT, INVALID_SSH_CONNECTION
}
class EntryDraftResult internal constructor(val json: String?, val error: EntryDraftFailure?) {
    override fun toString() = "EntryDraftResult(redacted)"
}

/** Manual form assembly and edit metadata policy. No filesystem, clock, or platform model dependency.
 * Thumbnail artwork/name resolution belongs to presentation; callers supply the resolved name.
 * Successful results are complete one-entry documents, never metadata-only replacement DTOs.
 */
class EntryDraftCodec {
    fun offerableKinds(): List<String> = listOf("TOTP", "HOTP", "MOTP", "STEAM", "NOTE", "SSH_KEY")

    /** Assemble FairEmail material without dropping unknown account/identity JSON fields. */
    fun email(accountJson: String, identitiesJson: String, thumbnail: String,
        now: Long): EntryDraftResult = checked {
        require(accountJson.length <= 128 * 1024 && identitiesJson.length <= 128 * 1024)
        val account = EntryJsonText.parse(accountJson) as? EntryObject
            ?: reject(EntryDraftFailure.INVALID_PARAMETERS)
        val identities = EntryJsonText.parse(identitiesJson) as? EntryArray
            ?: reject(EntryDraftFailure.INVALID_PARAMETERS)
        val envelope = EntryObject(linkedMapOf(
            "fairmail_account" to account, "fairmail_identities" to identities))
        val bytes = envelope.json().encodeToByteArray(throwOnInvalidSequence = true)
        val encoded = try {
            require(CredentialMaterialCodec().emailValid(bytes))
            InterchangeEncoding.base32(bytes)
        } finally { bytes.fill(0) }
        val first = identities.values.firstOrNull() as? EntryObject
            ?: reject(EntryDraftFailure.INVALID_PARAMETERS)
        val issuer = (first["email"] as? EntryText)?.value ?: reject(EntryDraftFailure.INVALID_PARAMETERS)
        val rawName = (account["name"] as? EntryText)?.value ?: ""
        validated(linkedMapOf(
            "secret" to EntryText(encoded), "issuer" to EntryText(issuer),
            "label" to EntryText(if (rawName.isBlank()) issuer else rawName),
            "digits" to EntryNumber("6"), "type" to EntryText("EMAIL"),
            "algorithm" to EntryText("SHA1"), "thumbnail" to EntryText(thumbnail),
            "last_used" to EntryNumber(now.toString()), "used_frequency" to EntryNumber("0")))
    }

    /** General editor submission. Blank sensitive fields retain stored values unless explicitly cleared.
     * Session/selection admission is presentation-owned; this independently checks record kind and transitions.
     */
    fun submit(existingDocument: String?, kind: String, fields: Map<String, String>,
        thumbnail: String, existingDefaultThumbnail: String, validThumbnailOverride: String?,
        preserveCustomThumbnail: Boolean, now: Long): EntryDraftResult = checked {
        val old = existingDocument?.let { single(it) }
        try {
            val oldKind = old?.parameters?.kind?.name
            fun previous(name: String) = (old?.field(name) as? EntryText)?.value.orEmpty()
            fun text(name: String, fallback: String = "") = fields[name] ?: fallback
            require(EntryDraftEditPolicy.permits(oldKind, kind, text("secret"),
                text("clearPin") == "true", text("pin"),
                text("clearSshPassword") == "true", text("sshPassword"),
                text("clearHiddenLabel") == "true", text("hiddenLabel")))
            // Notes are verbatim text: whitespace-only input is a replacement, not an empty field.
            val emptySecret = if (kind == "NOTE") text("secret").isEmpty() else text("secret").isBlank()
            val material = EntryDraftEditPolicy.materialPlan(oldKind, kind, emptySecret,
                text("privateKey").isEmpty(), text("publicKey").isEmpty(), text("pin").isEmpty(),
                text("sshPassword").isEmpty(), text("hiddenLabel").isEmpty(),
                text("clearPin") == "true", text("clearSshPassword") == "true", text("clearHiddenLabel") == "true")
            val secret = material.secret.resolve(text("secret")) {
                when (kind) {
                    "NOTE", "MOTP" -> {
                        val bytes = InterchangeEncoding.unbase32(previous("secret"))
                        try { bytes.decodeToString(throwOnInvalidSequence = true) } finally { bytes.fill(0) }
                    }
                    "SSH_KEY" -> ""
                    else -> previous("secret")
                }
            }
            // Decode stored SSH material only if at least one field needs it.
            val priorKeys by lazy {
                val bytes = InterchangeEncoding.unbase32(previous("secret"))
                try { requireNotNull(CredentialMaterialCodec().sshDecode(bytes)).values } finally { bytes.fill(0) }
            }
            val privateKey = material.privateKey.resolve(text("privateKey")) { priorKeys[1] }
            val publicKey = material.publicKey.resolve(text("publicKey")) { priorKeys[0] }
            // Steam creation uses canonical parameters, but an edit must retain the selected
            // algorithm/step: silently resetting a legacy entry changes its generated codes.
            val parameters = EntryDraftEditPolicy.parameters(kind, old == null, text("digits", "6"),
                if (kind == "HOTP") text("counter", "0") else text("period", "30"),
                text("algorithm", old?.parameters?.algorithm?.name ?: "SHA1"))
            val resolved = mapOf("issuer" to text("issuer"), "label" to text("label"),
                "hiddenLabel" to if (kind == "SSH_KEY") "" else material.hiddenLabel.resolve(text("hiddenLabel")) { previous("hidden_label") },
                "secret" to secret, "digits" to parameters.digits,
                "timing" to parameters.timing, "algorithm" to parameters.algorithm,
                "pin" to material.pin.resolve(text("pin")) { previous("pin") },
                "publicKey" to publicKey, "privateKey" to privateKey, "sshHost" to text("sshHost"),
                "sshPort" to text("sshPort"), "sshUsername" to text("sshUsername"),
                "sshPassword" to material.sshPassword.resolve(text("sshPassword")) { previous("ssh_password") })
            val created = create(kind, resolved, thumbnail, old == null, now)
            val json = created.json ?: reject(created.error ?: EntryDraftFailure.INVALID_PARAMETERS)
            if (existingDocument == null) json else {
                val override = validThumbnailOverride?.takeIf { it != previous("thumbnail") }
                val result = preservingMetadata(existingDocument, json, existingDefaultThumbnail, override, preserveCustomThumbnail)
                result.json ?: reject(result.error ?: EntryDraftFailure.INVALID_PARAMETERS)
            }
        } finally { old?.destroy() }
    }

    fun create(kind: String, fields: Map<String, String>, thumbnail: String,
        newEntry: Boolean, now: Long): EntryDraftResult = checked {
        if (kind !in offerableKinds()) reject(EntryDraftFailure.KIND_NOT_OFFERABLE)
        require(fields.size <= 20 && fields.values.all { it.length <= 65544 } && thumbnail.length <= 1024)
        fun text(name: String, default: String = "") = fields[name] ?: default
        val issuer = text("issuer"); val label = text("label")
        val secret = text("secret")
        val algorithm = text("algorithm", "SHA1")
        require(algorithm in EntryRecordAlgorithm.entries.map { it.name })
        val output = linkedMapOf<String, EntryValue>()
        fun put(name: String, value: String) { output[name] = EntryText(value) }
        fun number(name: String, value: Long) { output[name] = EntryNumber(value.toString()) }
        var digits = 6
        var period = 30
        var counter = 0L
        var ssh: Map<String, EntryValue> = emptyMap()
        val bytes = when (kind) {
            "SSH_KEY" -> {
                if (label.isBlank() && issuer.isBlank()) reject(EntryDraftFailure.TITLE_REQUIRED)
                val publicKey = text("publicKey")
                val privateKey = text("privateKey").ifEmpty { secret }
                if (publicKey.isBlank() && privateKey.isBlank()) reject(EntryDraftFailure.SSH_KEY_REQUIRED)
                if ('\u0000' in publicKey || '\u0000' in privateKey) reject(EntryDraftFailure.INVALID_SECRET)
                ssh = sshConnection(fields)
                CredentialMaterialCodec().sshEncode(publicKey, privateKey) ?: reject(EntryDraftFailure.INVALID_SECRET)
            }
            "NOTE" -> {
                if (label.isBlank()) reject(EntryDraftFailure.TITLE_REQUIRED)
                // Count Unicode code points, not UTF-16 units or grapheme clusters.
                val count = secret.indices.count { i -> i == 0 || !(secret[i].isLowSurrogate() && secret[i - 1].isHighSurrogate()) }
                if (count !in 1..200) reject(EntryDraftFailure.INVALID_SECRET)
                secret.encodeToByteArray(throwOnInvalidSequence = true)
            }
            "MOTP" -> {
                val cleaned = sanitize(secret)
                if (cleaned.isEmpty() || cleaned.length % 2 != 0 || cleaned.any { it !in "0123456789abcdefABCDEF" }) reject(EntryDraftFailure.INVALID_SECRET)
                cleaned.encodeToByteArray(throwOnInvalidSequence = true)
            }
            else -> {
                digits = text("digits", "6").trim().toIntOrNull() ?: reject(EntryDraftFailure.DIGITS_NOT_A_NUMBER)
                val timing = text("timing", "30").trim()
                if (kind == "HOTP") counter = timing.toLongOrNull() ?: reject(EntryDraftFailure.COUNTER_NOT_A_NUMBER)
                else period = timing.toIntOrNull() ?: reject(EntryDraftFailure.PERIOD_NOT_A_NUMBER)
                try { InterchangeEncoding.unbase32(sanitize(secret)) }
                catch (_: IllegalArgumentException) { reject(EntryDraftFailure.INVALID_SECRET) }
            }
        }
        try {
            if (bytes.isEmpty() || bytes.size > if (kind == "SSH_KEY") 65544 else 2048) reject(EntryDraftFailure.INVALID_SECRET)
            put("secret", InterchangeEncoding.base32(bytes))
        } finally { bytes.fill(0) }
        put("issuer", issuer); put("label", label); number("digits", digits.toLong())
        put("type", kind); put("algorithm", if (kind == "SSH_KEY") "SHA1" else algorithm)
        put("thumbnail", thumbnail); number("last_used", if (newEntry) now else 0); number("used_frequency", 0)
        when (kind) {
            "TOTP" -> number("period", period.toLong())
            "STEAM" -> if (period != 30) number("period", period.toLong())
            "HOTP" -> number("counter", counter)
            "MOTP" -> if (text("pin").isNotEmpty()) put("pin", text("pin"))
        }
        // The legacy SSH form intentionally never attached the hidden-label field.
        if (kind != "SSH_KEY" && text("hiddenLabel").isNotEmpty()) put("hidden_label", text("hiddenLabel"))
        output.putAll(ssh)
        validated(output)
    }

    /** Keep opaque extensions, exact Int64 usage, concealment and custom thumbnails on edits.
     * The editor still owns session-generation checks and persistence-before-publication.
     */
    fun preservingMetadata(existing: String, replacement: String, existingDefaultThumbnail: String,
        overrideThumbnail: String?, preserveCustomThumbnail: Boolean): EntryDraftResult = checked {
        val old = single(existing)
        try {
            val fresh = single(replacement)
            try {
                val result = fresh.fields().toMutableMap()
                if (old.parameters.kind == EntryRecordKind.SSH_KEY && fresh.parameters.kind == EntryRecordKind.SSH_KEY) {
                    old.field("hidden_label")?.let { result["hidden_label"] = it }
                }
                for ((name, json) in old.extensionFieldsJson()) result[name] = EntryJsonText.parse(json)
                if (old.metadata.detailsVisible) result["details_visible"] = EntryBoolean(true) else result.remove("details_visible")
                result["last_used"] = EntryNumber(old.metadata.lastUsed.toString())
                result["used_frequency"] = EntryNumber(old.metadata.usedFrequency.toString())
                val previous = (old.field("thumbnail") as? EntryText)?.value ?: "Default"
                if (!overrideThumbnail.isNullOrEmpty()) result["thumbnail"] = EntryText(overrideThumbnail)
                else if (preserveCustomThumbnail && previous.isNotEmpty() && previous != existingDefaultThumbnail) result["thumbnail"] = EntryText(previous)
                validated(result)
            } finally { fresh.destroy() }
        } finally { old.destroy() }
    }

    private fun sshConnection(fields: Map<String, String>): Map<String, EntryValue> {
        val codec = SshEntryCodec()
        val port = codec.parsePort(fields["sshPort"] ?: "") ?: reject(EntryDraftFailure.INVALID_SSH_PORT)
        val connection = try { codec.destination(fields["sshHost"] ?: "", port,
            fields["sshUsername"] ?: "", fields["sshPassword"] ?: "") }
        catch (_: IllegalArgumentException) { reject(EntryDraftFailure.INVALID_SSH_CONNECTION) }
        val host = connection?.host ?: ""
        val user = connection?.username ?: ""
        val password = connection?.password ?: ""
        return buildMap {
            if (host.isNotEmpty()) put("ssh_host", EntryText(host))
            if (user.isNotEmpty()) put("ssh_username", EntryText(user))
            if (password.isNotEmpty()) put("ssh_password", EntryText(password))
            if (port != 0) put("ssh_port", EntryNumber(port.toString()))
        }
    }
    // Unicode White_Space (the legacy iOS form's ICU \s set), explicit on every target.
    private fun sanitize(secret: String): String = secret.filterNot {
        it in '\u0009'..'\u000d' || it == ' ' || it == '\u0085' || it == '\u00a0' ||
            it == '\u1680' || it in '\u2000'..'\u200a' || it == '\u2028' || it == '\u2029' ||
            it == '\u202f' || it == '\u205f' || it == '\u3000'
    }
    private fun single(text: String): EntryRecord {
        val document = EntryDocumentCodec().decode(text).document ?: reject(EntryDraftFailure.INVALID_PARAMETERS)
        return try {
            require(document.entries.size == 1)
            EntryRecord(EntryObject(document.entries.single().fields()))
        } finally { document.destroy() }
    }
    private fun validated(fields: Map<String, EntryValue>): String {
        val record = EntryRecord(EntryObject(fields))
        return try {
            val text = "[" + checkNotNull(record.json()) + "]"
            val checked = EntryDocumentCodec().decode(text).document ?: reject(EntryDraftFailure.INVALID_PARAMETERS)
            checked.destroy()
            text
        } finally { record.destroy() }
    }
    private class Rejected(val failure: EntryDraftFailure) : IllegalArgumentException()
    private fun reject(error: EntryDraftFailure): Nothing = throw Rejected(error)
    private inline fun checked(block: () -> String): EntryDraftResult = try {
        EntryDraftResult(block(), null)
    } catch (error: Rejected) { EntryDraftResult(null, error.failure) }
    catch (_: IllegalArgumentException) { EntryDraftResult(null, EntryDraftFailure.INVALID_PARAMETERS) }
}
