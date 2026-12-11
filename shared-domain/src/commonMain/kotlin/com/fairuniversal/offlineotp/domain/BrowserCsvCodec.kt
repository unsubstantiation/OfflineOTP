package com.fairuniversal.offlineotp.domain


/** Parser for plaintext browser password exports. Callers must protect both input and results. */
object BrowserCsvCodec {
    // The vault and its Base32-encoded JSON must still fit the existing 16 MiB document limit.
    const val MAX_FILE_BYTES = 4 * 1024 * 1024
    const val MAX_FIELD_CHARS = 64 * 1024
    const val MAX_COLUMNS = 64
    const val MAX_ROWS = EntryDocumentCodec.MAX_ENTRIES

    enum class Browser { CHROME, FIREFOX, SAFARI }
    enum class Error { TOO_LARGE, INVALID_UTF8, INVALID_CSV, UNSUPPORTED_FORMAT, TOO_MANY_ROWS }

    sealed class Result {
        class Success(val browser: Browser, val columns: List<String>, val rows: List<Row>) : Result() {
            override fun toString(): String = "BrowserCsvCodec.Success(redacted)"
        }
        class Failure(val error: Error) : Result()
    }

    /** Includes every exported column, including optional notes, OTPAuth and browser metadata. */
    class Row internal constructor(private val values: List<String>) {
        fun valueAt(index: Int): String = values[index]
        val size: Int get() = values.size
        override fun toString(): String = "BrowserCsvCodec.Row(redacted)"
    }

    /** Parses a UTF-8 CSV file without modifying [bytes]; no errors include source contents. */
    fun parse(bytes: ByteArray): Result = try {
        val prepared = CsvPrelude.prepare(bytes, MAX_FILE_BYTES)
        val required = setOf("url", "username", "password")
        val browser = when {
            !prepared.names.containsAll(required) -> throw CsvPrelude.Rejected("UNSUPPORTED_FORMAT")
            "title" in prepared.names -> Browser.SAFARI
            "name" in prepared.names -> Browser.CHROME
            "httprealm" in prepared.names || "formactionorigin" in prepared.names || "guid" in prepared.names -> Browser.FIREFOX
            else -> throw CsvPrelude.Rejected("UNSUPPORTED_FORMAT")
        }
        val rows = CsvPrelude.dataRows(prepared).map { Row(it) }
        Result.Success(browser, prepared.columns.toList(), rows)
    } catch (invalid: CsvPrelude.Rejected) {
        Result.Failure(Error.valueOf(invalid.error))
    }
}
