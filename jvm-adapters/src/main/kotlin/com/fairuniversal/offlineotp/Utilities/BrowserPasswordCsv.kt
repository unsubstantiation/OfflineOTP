package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.BrowserCsvCodec

/** Parser for plaintext browser password exports. Callers must protect both input and results. */
object BrowserPasswordCsv {
    // The vault and its Base32-encoded JSON must still fit the existing 16 MiB document limit.
    const val MAX_FILE_BYTES = BrowserCsvCodec.MAX_FILE_BYTES
    const val MAX_FIELD_CHARS = BrowserCsvCodec.MAX_FIELD_CHARS
    const val MAX_COLUMNS = BrowserCsvCodec.MAX_COLUMNS
    const val MAX_ROWS = BrowserCsvCodec.MAX_ROWS

    enum class Browser { CHROME, FIREFOX, SAFARI }
    enum class Error { TOO_LARGE, INVALID_UTF8, INVALID_CSV, UNSUPPORTED_FORMAT, TOO_MANY_ROWS }

    sealed class Result {
        class Success(val browser: Browser, val columns: List<String>, val rows: List<Row>) : Result() {
            override fun toString(): String = "BrowserPasswordCsv.Success(redacted)"
        }
        class Failure(val error: Error) : Result()
    }

    /** Includes every exported column, including optional notes, OTPAuth and browser metadata. */
    class Row internal constructor(private val row: BrowserCsvCodec.Row) {
        fun valueAt(index: Int): String = row.valueAt(index)
        val size: Int get() = row.size
        override fun toString(): String = "BrowserPasswordCsv.Row(redacted)"
    }

    @JvmStatic
    fun parse(bytes: ByteArray): Result = when (val parsed = BrowserCsvCodec.parse(bytes)) {
        is BrowserCsvCodec.Result.Failure -> Result.Failure(Error.valueOf(parsed.error.name))
        is BrowserCsvCodec.Result.Success -> Result.Success(Browser.valueOf(parsed.browser.name), parsed.columns,
            parsed.rows.map(::Row))
    }
}
