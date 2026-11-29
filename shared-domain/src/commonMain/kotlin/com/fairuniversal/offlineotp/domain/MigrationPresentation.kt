package com.fairuniversal.offlineotp.domain

/** Seed-free migration presentation; diagnostics never include the submitted QR text. */
object MigrationPresentation {
    val title: String get() = "Google Authenticator import"
    val duplicateNotice: String get() = "Only import an export you trust. Accounts with matching OTP settings, names, and issuers will be skipped. Other accounts with an existing issuer will be added if you continue."
    val invalid: String get() = "Invalid Google Authenticator export. No accounts from this code were imported."
    val unsupported: String get() = "This export contains an unsupported version, field, account type, algorithm, or digit count. No accounts from this code were imported."
    val expectedQR: String get() = "Choose another QR code from the same Google Authenticator export."
    val alreadyScanned: String get() = "This export QR code was already scanned."
    val wrongBatch: String get() = "This code belongs to a different export. Choose a code from the original export."
    val tooMany: String get() = "This export has more accounts than the vault can import."
    val unnamed: String get() = "Unnamed account"
    val saveFailed: String get() = "Could not save the imported accounts. Check the vault and try again."
    fun progress(received: Int, expected: Int): String = "Scanned $received of $expected QR codes. Scan or choose the next code from the same export."
    fun confirm(count: Int): String = "Import $count accounts from this export?"
    fun finished(added: Int, skipped: Int): String = "Imported $added accounts; skipped $skipped identical accounts."
    fun more(count: Int): String = "and $count more"
    fun error(error: PortableMigrationError): String = if (error == PortableMigrationError.UNSUPPORTED) unsupported else invalid
    fun message(status: PortableBatchStatus): String = when (status) {
        PortableBatchStatus.DUPLICATE -> alreadyScanned
        PortableBatchStatus.DIFFERENT_EXPORT -> wrongBatch
        PortableBatchStatus.TOO_MANY -> tooMany
        else -> ""
    }
    fun preview(issuers: List<String>, labels: List<String>): String {
        require(issuers.size == labels.size && issuers.size <= EntryDocumentCodec.MAX_ENTRIES)
        val names = issuers.indices.take(12).map { index ->
            listOf(clean(issuers[index]), clean(labels[index])).filter { it.isNotEmpty() }.joinToString(" — ").ifEmpty { unnamed }
        }.toMutableList()
        if (issuers.size > names.size) names.add(more(issuers.size - names.size))
        return confirm(issuers.size) + "\n\n" + names.joinToString("\n") + "\n\n" + duplicateNotice
    }
    private fun clean(text: String): String {
        val out = StringBuilder()
        var index = 0
        while (index < text.length) {
            val char = text[index++]
            if (char.isHighSurrogate()) {
                if (index >= text.length || !text[index].isLowSurrogate()) continue
                val low = text[index++]
                val code = 0x10000 + ((char.code - 0xd800) shl 10) + low.code - 0xdc00
                if (code == 0x110bd || code == 0x110cd || code in 0x13430..0x1343f || code in 0x1bca0..0x1bca3 ||
                    code in 0x1d173..0x1d17a || code == 0xe0001 || code in 0xe0020..0xe007f) continue
                out.append(char).append(low)
            } else if (!char.isLowSurrogate() && char.category !in listOf(CharCategory.CONTROL, CharCategory.FORMAT,
                    CharCategory.LINE_SEPARATOR, CharCategory.PARAGRAPH_SEPARATOR)) out.append(char)
        }
        val clean = out.toString().trim()
        val end = minOf(100, clean.length)
        return clean.substring(0, if (end > 0 && clean[end - 1].isHighSurrogate()) end - 1 else end)
    }
}
