package com.fairuniversal.offlineotp.domain

/** SDK arguments plus the exact YKOATH identifier they represent. No secret material. */
class OathRenameNames(val account: String, val issuer: String?, val identifier: String)

/** Naming only: never changes the seed, algorithm, period or counter. */
class OathRenamePolicy {
    fun names(counterBased: Boolean, period: Long, issuer: String, account: String): OathRenameNames? {
        if (account.isEmpty() || account.length > EntryMetadata.MAX_TEXT_CHARS ||
            issuer.length > EntryMetadata.MAX_TEXT_CHARS ||
            (!counterBased && period !in 1L..InterchangeLimits.MAX_PERIOD_SECONDS.toLong()) ||
            ':' in issuer || (issuer.isEmpty() && ':' in account) || unsafe(account) || unsafe(issuer)) return null
        var name = account
        var source = issuer.ifEmpty { null }
        if (!counterBased && period == 30L && literalPeriod(source ?: name)) {
            if (source != null) source = "30/$source" else name = "30/$name"
        }
        val id = sdkIdentifier(counterBased, period, source, name)
        if (id.encodeToByteArray().size > 64) return null
        return OathRenameNames(name, source, id)
    }

    /** Compare with the raw OLD credential ID before sending rename: the SDK reconstructs it. */
    fun sdkIdentifier(counterBased: Boolean, period: Long, issuer: String?, account: String): String =
        (if (!counterBased && period != 30L) "$period/" else "") +
            (issuer?.let { "$it:" } ?: "") + account

    private fun literalPeriod(text: String): Boolean {
        val slash = text.indexOf('/')
        return slash > 0 && text.substring(0, slash).all { it in '0'..'9' }
    }

    private fun unsafe(text: String): Boolean {
        var index = 0
        while (index < text.length) {
            val char = text[index++]
            if (char.isHighSurrogate()) {
                if (index == text.length || !text[index].isLowSurrogate()) return true
                val code = 0x10000 + ((char.code - 0xd800) shl 10) + (text[index++].code - 0xdc00)
                // Supplementary Unicode Cf characters (Char.category only accepts UTF-16 units).
                if (code == 0x110bd || code == 0x110cd || code in 0x13430..0x1343f ||
                    code in 0x1bca0..0x1bca3 || code in 0x1d173..0x1d17a ||
                    code == 0xe0001 || code in 0xe0020..0xe007f) return true
            } else if (char.isLowSurrogate() || char.category in listOf(CharCategory.CONTROL,
                    CharCategory.FORMAT, CharCategory.LINE_SEPARATOR, CharCategory.PARAGRAPH_SEPARATOR)) return true
        }
        return false
    }
}
