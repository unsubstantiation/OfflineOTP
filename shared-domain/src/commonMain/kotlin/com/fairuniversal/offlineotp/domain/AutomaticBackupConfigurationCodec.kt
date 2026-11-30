package com.fairuniversal.offlineotp.domain

import kotlin.io.encoding.Base64

/** Local vault-encrypted configuration, not an export. Native bookmarks are opaque but bounded.
 * Immutable JSON strings are sensitive and cannot promise physical zeroization.
 */
class AutomaticBackupConfigurationRecord internal constructor(
    val folder: String, val password: String, val minutes: Int, val keep: Int,
    val vaultCopy: Boolean, val bookmarkBase64: String?, private val encoded: String
) {
    fun document(): String = encoded
    /** Caller owns and must clear the returned bookmark bytes after resolution. */
    fun bookmarkBytes(): ByteArray? = bookmarkBase64?.let { InterchangeEncoding.unbase64(it) }
    override fun toString() = "AutomaticBackupConfigurationRecord(redacted)"
}

class AutomaticBackupConfigurationCodec {
    /** Only validated records can be projected; unsupported schemas have no partial result. */
    fun decode(text: String): AutomaticBackupConfigurationRecord? {
        val encoded = canonical(text) ?: return null
        val root = EntryJsonText.parse(encoded) as EntryObject
        fun string(key: String) = (root[key] as EntryText).value
        fun number(key: String) = (root[key] as EntryNumber).decimal.toInt()
        return AutomaticBackupConfigurationRecord(string("folder"), string("password"), number("minutes"),
            number("keep"), number("version") == 3, (root["bookmark"] as? EntryText)?.value, encoded)
    }
    fun create(folder: String, password: String, minutes: Int, keep: Int, vaultCopy: Boolean,
        bookmarkBase64: String?): AutomaticBackupConfigurationRecord? {
        val text = encode(folder, password, minutes, keep, vaultCopy) ?: return null
        if (bookmarkBase64 == null) return decode(text)
        if (bookmarkBase64.length > 43692) return null
        val root = EntryJsonText.parse(text) as EntryObject
        val fields = LinkedHashMap(root.fields)
        fields["bookmark"] = EntryText(bookmarkBase64)
        return decode(EntryObject(fields).json())
    }

    /** Borrowed native grant bytes; serialization never mutates the caller's buffer. */
    fun createWithBookmark(folder: String, password: String, minutes: Int, keep: Int, vaultCopy: Boolean,
        bookmark: ByteArray?): AutomaticBackupConfigurationRecord? {
        if (bookmark != null && bookmark.size !in 1..BackupLocationPolicy.MAX_BOOKMARK_BYTES) return null
        return create(folder, password, minutes, keep, vaultCopy, bookmark?.let { Base64.encode(it) })
    }

    fun canonical(text: String): String? {
        if (text.isEmpty() || text.length > 65536 || EntryDocumentCodec.utf8Size(text) > 65536) return null
        return try {
            val root = EntryJsonText.parse(text) as? EntryObject ?: return null
            require(root.fields.keys.all { it in setOf("version", "folder", "password", "minutes", "keep", "mode", "recipientKeys", "requiresSigning", "bookmark") })
            fun string(key: String) = (root[key] as? EntryText)?.value ?: error("Invalid configuration")
            fun number(key: String) = (root[key] as? EntryNumber)?.decimal?.toIntOrNull() ?: error("Invalid configuration")
            val version = number("version"); val folder = string("folder"); val password = string("password")
            require(folder.length in 1..4096 && BackupAutomationPolicy().timing(number("minutes"), number("keep")))
            require(root["requiresSigning"] == null || root["requiresSigning"] is EntryBoolean)
            val signing = (root["requiresSigning"] as? EntryBoolean)?.value == true
            require(root["recipientKeys"] == null)
            when (version) {
                1 -> require(password.length in 1..EntryMetadata.MAX_TEXT_CHARS && root["mode"] == null && root["recipientKeys"] == null && !signing)
                3 -> require(string("mode") == "vault-copy" && password.isEmpty() && root["recipientKeys"] == null && !signing)
                else -> error("Invalid version")
            }
            root["bookmark"]?.let {
                val bookmark = it as? EntryText ?: error("Invalid bookmark")
                require(bookmark.value.length <= 43692)
                val bytes = InterchangeEncoding.unbase64(bookmark.value)
                try { require(bytes.size <= 32768) } finally { bytes.fill(0) }
            }
            root.json()
        } catch (_: Exception) { null }
    }
    fun encode(folder: String, password: String, minutes: Int, keep: Int, vaultCopy: Boolean): String? {
        if (folder.length !in 1..4096 || password.length > EntryMetadata.MAX_TEXT_CHARS ||
            !BackupAutomationPolicy().timing(minutes, keep)) return null
        val version = if (vaultCopy) 3 else 1
        val fields = linkedMapOf<String, EntryValue>("version" to EntryNumber(version.toString()), "folder" to EntryText(folder),
            "password" to EntryText(password), "minutes" to EntryNumber(minutes.toString()), "keep" to EntryNumber(keep.toString()))
        if (version == 3) fields["mode"] = EntryText("vault-copy")
        return canonical(EntryObject(fields).json())
    }
}
