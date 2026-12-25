package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.domain.ThunderbirdEntryCodec
import java.util.UUID

/** JVM adapter for the shared [ThunderbirdEntryCodec]: Thunderbird's login CSV to and from email entries. */
object ThunderbirdImport {
    private val uuid = { UUID.randomUUID().toString() }

    @JvmStatic
    fun isExportable(entry: Entry): Boolean = entry.isEmail()

    /** Email entries for the accounts in a Thunderbird CSV; the caller commits them atomically. */
    @JvmStatic
    fun prepare(bytes: ByteArray): ArrayList<Entry> {
        val document = ThunderbirdEntryCodec().importFile(bytes, 0, uuid).json
            ?: throw IllegalArgumentException("Unsupported or invalid Thunderbird CSV")
        return VaultJson.stringToEntries(document)
    }

    /** One row for each account's incoming connection and one for each outgoing identity. */
    @JvmStatic
    fun exportCsv(selected: List<Entry>): ByteArray {
        require(selected.all { isExportable(it) }) { "Only email entries can be exported as Thunderbird" }
        return requireNotNull(ThunderbirdEntryCodec().exportFile(VaultJson.entriesToString(selected), uuid)) { "No entries to export" }
    }
}
