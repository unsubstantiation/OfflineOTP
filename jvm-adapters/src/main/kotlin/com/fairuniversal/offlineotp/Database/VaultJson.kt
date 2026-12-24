package com.fairuniversal.offlineotp.Database

import com.fairuniversal.offlineotp.Utilities.BoundedInputReader
import com.fairuniversal.offlineotp.Utilities.InputPolicy

import org.json.JSONObject
import com.fairuniversal.offlineotp.domain.EntryDocumentCodec

import java.util.ArrayList

/**
 * JVM adapter for the portable, all-or-nothing entry document contract. Native material codecs
 * validate payloads; shared-domain owns the field bag, schema and JSON transport. Opaque extension
 * numbers never need to pass through org.json to survive a file read/edit/save.
 *
 * The Android `DatabaseHelper` keeps a static surface and translates
 * [MalformedVaultException] back into its own `VaultException(CORRUPT)`; bounds violations remain
 * [IllegalArgumentException].
 */
object VaultJson {

    /** Raised when a vault document cannot be serialized or parsed; never carries entry data. */
    class MalformedVaultException(message: String? = null, cause: Throwable? = null) :
        RuntimeException(message, cause)

    /** Bounded all-or-nothing writer: any per-entry failure becomes a malformed-vault result. */
    @JvmStatic
    fun entriesToString(entries: List<Entry>?): String {
        if (entries == null || entries.size > InputPolicy.MAX_ENTRIES)
            throw IllegalArgumentException("Too many entries")
        val encodedEntries = ArrayList<String>()
        try {
            for (entry in entries) {
                entry.validate()
                encodedEntries.add(entry.portableJson())
            }
            val document = encodedEntries.joinToString(",", "[", "]")
            require(document.length <= BoundedInputReader.MAX_DOCUMENT_BYTES)
            InputPolicy.jsonDepth(document)
            val encoded = document.toByteArray(Charsets.UTF_8)
            try { require(encoded.size <= BoundedInputReader.MAX_DOCUMENT_BYTES) }
            finally { encoded.fill(0) }
            return EntryDocumentCodec().roundTrip(document) ?: throw IllegalArgumentException("Invalid entry document")
        } catch (error: Exception) {
            throw MalformedVaultException(cause = error)
        }
    }

    /**
     * Runs one shared document edit on a copy of [entry]; null from [edit] means the shared rules
     * refused it. The caller owns the result and [entry] is untouched.
     */
    @JvmStatic
    fun edited(entry: Entry, edit: (String) -> String?): Entry {
        val json = edit(entriesToString(listOf(entry))) ?: throw IllegalArgumentException("Invalid entry edit")
        // The runtime tint is the one field the document does not carry.
        return stringToEntries(json).single().also { it.setColor(entry.getColor()) }
    }

    /** All-or-nothing parser. Never return a prefix of a malformed backup. */
    @JvmStatic
    fun stringToEntries(data: String?): ArrayList<Entry> {
        val entries = ArrayList<Entry>()
        try {
            if (data == null || data.length > BoundedInputReader.MAX_DOCUMENT_BYTES)
                throw IllegalArgumentException()
            InputPolicy.jsonDepth(data)
            val document = EntryDocumentCodec().decode(data).document ?: throw IllegalArgumentException("Invalid entry document")
            try {
                for (record in document.entries) {
                    val entry = Entry(JSONObject(requireNotNull(record.materialJson())))
                    entry.setPortableExtensions(record.extensionFieldsJson())
                    entries.add(entry)
                }
            } finally { document.destroy() }
            return entries
        } catch (error: MalformedVaultException) {
            throw error
        } catch (error: Exception) {
            for (entry in entries) entry.destroy()
            throw MalformedVaultException(cause = error)
        }
    }
}
