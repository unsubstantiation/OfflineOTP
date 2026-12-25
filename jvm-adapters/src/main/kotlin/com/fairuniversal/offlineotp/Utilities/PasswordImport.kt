package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.domain.PasswordEntryCodec

/** JVM adapter for the shared [PasswordEntryCodec] import. The caller owns the entries and commits them atomically. */
object PasswordImport {
    enum class Mode { INDIVIDUAL, ARCHIVE }

    fun prepare(bytes: ByteArray, filename: String, mode: Mode): ArrayList<Entry> {
        val document = PasswordEntryCodec().importFile(filename, bytes, mode == Mode.ARCHIVE, 0).json
            ?: throw IllegalArgumentException("Unsupported or invalid password file")
        return VaultJson.stringToEntries(document).also { entries ->
            entries.forEach { it.setThumbnailFromIssuer(it.getIssuer().ifBlank { it.getLabel() }) }
        }
    }
}
