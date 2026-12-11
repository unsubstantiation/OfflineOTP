package com.fairuniversal.offlineotp.domain

/**
 * Strict shared prelude of the CSV credential codecs: UTF-8 decode (throwing on invalid
 * sequences), BOM stripping, record reading, header normalization and duplicate/empty-column
 * rejection. Each codec validates the header semantics itself; both map [Rejected.error] onto
 * their own identically spelled `Error` enum. The payload reads and the RFC 4180 writing stay in
 * the codecs.
 */
internal object CsvPrelude {

    /** A rejected prelude; [error] matches both codecs' `Error` enum names. */
    class Rejected(val error: String) : RuntimeException()

    /** The decoded records and derived header views. */
    data class Prepared(
        /** The header row, exactly as decoded. */
        val columns: List<String>,
        /** Every record, header included. */
        val records: List<List<String>>,
        /** The trimmed, lower-cased header names. */
        val names: Set<String>,
    )

    fun prepare(bytes: ByteArray, maxFileBytes: Int): Prepared {
        if (bytes.isEmpty() || bytes.size > maxFileBytes) throw Rejected("TOO_LARGE")
        val text = try { bytes.decodeToString(throwOnInvalidSequence = true) }
        catch (_: Exception) { throw Rejected("INVALID_UTF8") }
        val records = try { CsvSyntax.readRecords(text.removePrefix("\uFEFF")) }
        catch (invalid: CsvSyntaxRejected) { throw Rejected(invalid.error) }
        if (records.isEmpty()) throw Rejected("INVALID_CSV")
        val columns = records.first()
        val normalized = columns.map { it.trim().lowercase() }
        if (normalized.any { it.isEmpty() } || normalized.toSet().size != normalized.size)
            throw Rejected("INVALID_CSV")
        return Prepared(columns, records, normalized.toSet())
    }

    /** Every data row, each required to match the header width. */
    fun dataRows(prepared: Prepared): List<List<String>> {
        if (prepared.records.size == 1) throw Rejected("INVALID_CSV")
        return prepared.records.drop(1).map { row ->
            if (row.size != prepared.columns.size) throw Rejected("INVALID_CSV")
            row
        }
    }
}
