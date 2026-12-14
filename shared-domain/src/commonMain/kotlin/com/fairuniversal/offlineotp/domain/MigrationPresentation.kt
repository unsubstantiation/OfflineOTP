package com.fairuniversal.offlineotp.domain

/** Seed-free migration presentation; diagnostics never include the submitted QR text. */
object MigrationPresentation {
    val title: String get() = "Google Authenticator import"
    val duplicateNotice: String get() = "Only import an export you trust. Exact duplicates are skipped. Additional accounts with an issuer already used in the vault or this export follow the option selected before collecting this batch."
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
    fun finished(added: Int, skipped: Int): String = "Imported $added accounts; skipped $skipped duplicate accounts."
    fun more(count: Int): String = "and $count more"
    fun error(error: PortableMigrationError): String = if (error == PortableMigrationError.UNSUPPORTED) unsupported else invalid
    fun message(status: PortableBatchStatus): String = when (status) {
        PortableBatchStatus.DUPLICATE -> alreadyScanned
        PortableBatchStatus.DIFFERENT_EXPORT -> wrongBatch
        PortableBatchStatus.TOO_MANY -> tooMany
        else -> ""
    }
    private const val PREVIEW_CHARS = 100
    fun preview(issuers: List<String>, labels: List<String>): String {
        require(issuers.size == labels.size && issuers.size <= EntryDocumentCodec.MAX_ENTRIES)
        val names = issuers.indices.take(12).map { index ->
            // The same name rule the JVM hosts use, with this preview's own twelve-row bound.
            AccountName.of(issuers[index], labels[index], unnamed, maxChars = PREVIEW_CHARS)
        }.toMutableList()
        if (issuers.size > names.size) names.add(more(issuers.size - names.size))
        return confirm(issuers.size) + "\n\n" + names.joinToString("\n") + "\n\n" + duplicateNotice
    }
}
