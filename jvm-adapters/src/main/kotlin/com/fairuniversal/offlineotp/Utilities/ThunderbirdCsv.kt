package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.ThunderbirdCsvCodec

/** JVM adapter for [ThunderbirdCsvCodec]. Callers must protect both input and results. */
object ThunderbirdCsv {
    const val MAX_FILE_BYTES = ThunderbirdCsvCodec.MAX_FILE_BYTES
    const val MAX_FIELD_CHARS = ThunderbirdCsvCodec.MAX_FIELD_CHARS
    const val MAX_COLUMNS = ThunderbirdCsvCodec.MAX_COLUMNS
    const val MAX_ROWS = ThunderbirdCsvCodec.MAX_ROWS

    enum class Error { TOO_LARGE, INVALID_UTF8, INVALID_CSV, UNSUPPORTED_FORMAT, TOO_MANY_ROWS }

    sealed class Result {
        class Success(val columns: List<String>, val rows: List<Row>) : Result() {
            override fun toString(): String = "ThunderbirdCsv.Success(redacted)"
        }
        class Failure(val error: Error) : Result()
    }

    class Row internal constructor(private val row: ThunderbirdCsvCodec.Row) {
        fun valueAt(index: Int): String = row.valueAt(index)
        val size: Int get() = row.size
        override fun toString(): String = "ThunderbirdCsv.Row(redacted)"
    }

    /** CSV header we write for Thunderbird-compatible exports. */
    val EXPORT_COLUMNS = ThunderbirdCsvCodec.EXPORT_COLUMNS.toList()

    @JvmStatic
    fun parse(bytes: ByteArray): Result = when (val parsed = ThunderbirdCsvCodec.parse(bytes)) {
        is ThunderbirdCsvCodec.Result.Failure -> Result.Failure(Error.valueOf(parsed.error.name))
        is ThunderbirdCsvCodec.Result.Success -> Result.Success(parsed.columns,
            parsed.rows.map(::Row))
    }
    fun exportCsv(columns: List<String>, rows: List<List<String>>): ByteArray =
        ThunderbirdCsvCodec.exportCsv(columns, rows)
}
