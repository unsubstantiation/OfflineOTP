package com.fairuniversal.offlineotp.domain

enum class EntryMutationFailure { INVALID_DOCUMENT, NOT_HOTP, COUNTER_EXHAUSTED, USAGE_EXHAUSTED }
class EntryMutationResult internal constructor(val json: String?, val error: EntryMutationFailure?) {
    override fun toString() = "EntryMutationResult(redacted)"
}

/** Pure mutations of complete records. Callers persist the returned candidate before publishing it.
 * Immutable input documents are never modified, including on counter/usage exhaustion.
 */
class EntryMutationCodec {
    fun recordUse(document: String, now: Long, advanceHotp: Boolean): EntryMutationResult = change(document) { record, fields ->
        if (advanceHotp) {
            if (record.parameters.kind != EntryRecordKind.HOTP) return@change EntryMutationFailure.NOT_HOTP
            if (record.parameters.counter >= Long.MAX_VALUE - 1) return@change EntryMutationFailure.COUNTER_EXHAUSTED
            fields["counter"] = EntryNumber((record.parameters.counter + 1).toString())
        }
        if (record.metadata.usedFrequency == Long.MAX_VALUE) return@change EntryMutationFailure.USAGE_EXHAUSTED
        fields["last_used"] = EntryNumber(now.toString())
        fields["used_frequency"] = EntryNumber((record.metadata.usedFrequency + 1).toString())
        null
    }
    fun markImported(document: String, now: Long): EntryMutationResult = change(document) { _, fields ->
        fields["last_used"] = EntryNumber(now.toString()); null
    }
    /** Replace known fields while retaining newer-client metadata from the original record.
     * Original opaque fields win collisions; new opaque fields survive if absent originally.
     * Whether the card is revealed is the user's choice about the card, not part of the edit, so it
     * is kept. No other known field, secret or usage metadata is copied from the original.
     */
    fun replacing(document: String, replacement: String): EntryMutationResult {
        val original = EntryDocumentCodec().decode(document).document
            ?: return bad(EntryMutationFailure.INVALID_DOCUMENT)
        return try {
            if (original.entries.size != 1) return bad(EntryMutationFailure.INVALID_DOCUMENT)
            val extensions = original.entries.single().extensionFieldsJson()
            val visible = original.entries.single().metadata.detailsVisible
            change(replacement) { _, fields ->
                for ((name, json) in extensions) fields[name] = EntryJsonText.parse(json)
                if (visible) fields["details_visible"] = EntryBoolean(true) else fields.remove("details_visible")
                null
            }
        } finally { original.destroy() }
    }

    /** Presentation resolves/validates artwork names; the complete record is validated here. */
    fun setThumbnail(document: String, resolvedName: String): EntryMutationResult = change(document) { _, fields ->
        fields["thumbnail"] = EntryText(resolvedName)
        null
    }
    /** Patch only the OTP parameter; preserve the original secret, usage, artwork and extensions. */
    fun setPin(document: String, pin: String): EntryMutationResult = change(document) { record, fields ->
        if (record.parameters.kind != EntryRecordKind.MOTP || pin.length > OtpInputLimits.MAX_PIN_CHARS)
            return@change EntryMutationFailure.INVALID_DOCUMENT
        if (pin.isEmpty()) fields.remove("pin") else fields["pin"] = EntryText(pin)
        null
    }
    fun setCounter(document: String, counter: Long): EntryMutationResult = change(document) { record, fields ->
        if (record.parameters.kind != EntryRecordKind.HOTP) return@change EntryMutationFailure.NOT_HOTP
        if (counter < 0 || counter >= Long.MAX_VALUE) return@change EntryMutationFailure.COUNTER_EXHAUSTED
        fields["counter"] = EntryNumber(counter.toString())
        null
    }

    fun setDetailsVisible(document: String, visible: Boolean): EntryMutationResult = change(document) { _, fields ->
        if (visible) fields["details_visible"] = EntryBoolean(true) else fields.remove("details_visible")
        null
    }

    private inline fun change(document: String,
        operation: (EntryRecord, MutableMap<String, EntryValue>) -> EntryMutationFailure?): EntryMutationResult {
        val parsed = EntryDocumentCodec().decode(document).document ?: return bad(EntryMutationFailure.INVALID_DOCUMENT)
        return try {
            if (parsed.entries.size != 1) return bad(EntryMutationFailure.INVALID_DOCUMENT)
            val source = parsed.entries.single()
            val fields = source.fields().toMutableMap()
            operation(source, fields)?.let { return bad(it) }
            val candidate = EntryRecord(EntryObject(fields))
            try {
                val text = "[" + checkNotNull(candidate.json()) + "]"
                val checked = EntryDocumentCodec().decode(text).document ?: return bad(EntryMutationFailure.INVALID_DOCUMENT)
                checked.destroy()
                EntryMutationResult(text, null)
            }
            finally { candidate.destroy() }
        } catch (_: IllegalArgumentException) { bad(EntryMutationFailure.INVALID_DOCUMENT) }
        finally { parsed.destroy() }
    }
    private fun bad(error: EntryMutationFailure) = EntryMutationResult(null, error)
}
