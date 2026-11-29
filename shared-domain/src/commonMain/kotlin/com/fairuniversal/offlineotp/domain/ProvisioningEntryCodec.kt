package com.fairuniversal.offlineotp.domain

/** Complete record assembly shared by URI imports and confirmed migration accounts.
 * The seed stays caller-owned; platform artwork resolution is supplied as a name.
 */
class ProvisioningEntryCodec {
    fun assemble(kind: String, seed: ByteArray, period: Int, digits: Int, counter: Long,
        issuer: String, label: String, algorithm: String, tags: List<String>, thumbnail: String,
        newEntry: Boolean, now: Long): EntryDraftResult = try {
        val value = PortableOtp(EntryRecordKind.valueOf(kind), seed, period, digits, counter,
            issuer, label, EntryRecordAlgorithm.valueOf(algorithm), tags)
        try {
            val fields = linkedMapOf<String, EntryValue>(
                "secret" to EntryText(InterchangeEncoding.base32(seed)), "issuer" to EntryText(value.issuer),
                "label" to EntryText(value.label), "digits" to EntryNumber(value.digits.toString()),
                "type" to EntryText(value.kind.name), "algorithm" to EntryText(value.algorithm.name),
                "thumbnail" to EntryText(thumbnail), "last_used" to EntryNumber((if (newEntry) now else 0).toString()),
                "used_frequency" to EntryNumber("0"), "tags" to EntryArray(value.tags.map { EntryText(it) }))
            when (value.kind) {
                EntryRecordKind.TOTP -> fields["period"] = EntryNumber(value.period.toString())
                EntryRecordKind.HOTP -> fields["counter"] = EntryNumber(value.counter.toString())
                EntryRecordKind.STEAM -> if (value.period != 30) fields["period"] = EntryNumber(value.period.toString())
                else -> Unit
            }
            val document = EntryDocumentCodec().decode("[${EntryObject(fields).json()}]").document ?: throw IllegalArgumentException()
            try { EntryDraftResult(document.json() ?: throw IllegalArgumentException(), null) }
            finally { document.destroy() }
        } finally { value.destroy() }
    } catch (_: IllegalArgumentException) { EntryDraftResult(null, EntryDraftFailure.INVALID_PARAMETERS) }
}
