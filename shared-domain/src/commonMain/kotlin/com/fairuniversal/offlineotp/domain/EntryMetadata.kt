package com.fairuniversal.offlineotp.domain

/** First portable entry slice. Seed/key material, kind-specific fields and opaque extensions stay in the
 * existing engine record. Never rebuild an entire record from this deliberately partial model.
 * Usage values are signed 64-bit values; decoding adapters retain their existing defaults.
 */
class EntryMetadata(
    val issuer: String,
    val label: String,
    val hiddenLabel: String,
    val lastUsed: Long,
    val usedFrequency: Long,
    val detailsVisible: Boolean
) {
    fun validationError(): EntryMetadataError? = when {
        issuer.length > MAX_TEXT_CHARS || label.length > MAX_TEXT_CHARS || hiddenLabel.length > MAX_TEXT_CHARS -> EntryMetadataError.TEXT_TOO_LONG
        else -> null
    }

    override fun toString(): String = "EntryMetadata(redacted)"

    companion object {
        const val MAX_TEXT_CHARS = PortableInputLimits.MAX_TEXT_CHARS
    }
}

enum class EntryMetadataError { TEXT_TOO_LONG }
