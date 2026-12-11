package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.Database.Entry

/** Creates owned entries only; the caller commits them atomically to an unlocked vault. */
object PasswordImport {
    enum class Mode { INDIVIDUAL, ARCHIVE }
    // Every individual entry repeats the CSV headers. Bound expansion before building a batch.
    const val MAX_BATCH_PAYLOAD_BYTES = ImportBatch.MAX_BATCH_PAYLOAD_BYTES

    fun prepare(bytes: ByteArray, filename: String, mode: Mode): ArrayList<Entry> {
        require(bytes.isNotEmpty() && bytes.size <= BrowserPasswordCsv.MAX_FILE_BYTES)
        if (mode == Mode.ARCHIVE) return arrayListOf(Entry.passwordArchive(filename, bytes))
        val parsed = BrowserPasswordCsv.parse(bytes) as? BrowserPasswordCsv.Result.Success
            ?: throw IllegalArgumentException("Unsupported or invalid browser CSV")
        return ImportBatch.build(parsed.rows) { Entry.password(parsed.columns, it) }
    }
}
