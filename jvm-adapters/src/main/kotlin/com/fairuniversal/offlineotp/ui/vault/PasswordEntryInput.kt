package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.domain.PasswordEntryCodec
import com.fairuniversal.offlineotp.Utilities.PasswordCsvExport
import com.fairuniversal.offlineotp.domain.ThumbnailCatalog
import com.fairuniversal.offlineotp.ui.portable.PortableEmailField
import com.fairuniversal.offlineotp.domain.PasswordEditFieldPolicy

/** Password / archive creation and edit fields; never preload a stored password. */
data class PasswordEntryInput(
    val url: String = "",
    val username: String = "",
    val password: String = "",
    val issuer: String = "",
    val label: String = "",
    val thumbnail: String? = null,
    val extraFields: List<PortableEmailField>? = null,
    val customColumnsMode: Boolean = false,
    val archiveMode: Boolean = false,
    val archiveSizeBytes: Int = 0,
    val note: String = ""
) {
    /** Builds a new browser-CSV-exportable `PASSWORD` entry using the canonical Chrome column schema. */
    fun buildNew(): Entry {
        require(!archiveMode && !customColumnsMode) { "Unsupported password creation mode" }
        require(thumbnail.isNullOrEmpty() || thumbnail in ThumbnailCatalog.names) { "Unknown thumbnail" }
        val artwork = thumbnail.takeUnless { it.isNullOrEmpty() }
            ?: ThumbnailCatalog.resolveName(issuer.trim().ifEmpty { url.trim() }.ifEmpty { username.trim() })
        val document = PasswordEntryCodec().create(issuer, url, username, password, note, artwork, 0).json
            ?: throw IllegalArgumentException("Invalid password entry")
        return VaultJson.stringToEntries(document).single()
    }

    fun build(existing: Entry): Entry {
        require(thumbnail.isNullOrEmpty() || thumbnail in ThumbnailCatalog.names || thumbnail == existing.getThumbnailName()) {
            "Unknown thumbnail"
        }
        val draft = HashMap<String, String>()
        if (archiveMode || customColumnsMode) { draft["issuer"] = issuer; draft["label"] = label }
        else { draft["url"] = url; draft["username"] = username; draft["password"] = password }
        extraFields?.forEachIndexed { index, field -> draft["pwColVal:$index"] = field.value }
        if (customColumnsMode) require(draft.keys.count { it.startsWith("pwColVal:") } == existing.getPasswordFields().columns().size) {
            "Password column count changed"
        }
        return VaultJson.edited(existing) { document ->
            PasswordEntryCodec().edit(document, draft, thumbnail.takeUnless { it.isNullOrEmpty() }).json
        }
    }

    fun withoutPassword() = copy(
        password = "",
        extraFields = extraFields?.map { field ->
            if (field.kind == PortableEmailField.KIND_SECRET || PasswordEditFieldPolicy.secret(field.name)) field.copy(value = "") else field
        }
    )

    override fun toString() = "PasswordEntryInput(redacted)"

    companion object {

        /** Avoid silently rewriting conflicting aliases or inventing missing columns. */
        fun supports(entry: Entry): Boolean = PasswordCsvExport.supportsCommonEdit(entry)

        /** Every password and password-archive entry can open the full password editor. */
        fun supportsAny(entry: Entry): Boolean = entry.isPassword() || entry.isPasswordArchive()

        fun fromEntry(entry: Entry): PasswordEntryInput {
            require(supports(entry)) { "Unsupported password columns" }
            val fields = entry.getPasswordFields()
            val extras = fields.columns().indices.mapNotNull { idx ->
                val name = fields.columns()[idx]
                if (PasswordEditFieldPolicy.common(name)) null
                else PortableEmailField(name = name,
                    value = if (PasswordEditFieldPolicy.secret(name)) "" else fields.valueAt(idx),
                    kind = if (PasswordEditFieldPolicy.secret(name)) PortableEmailField.KIND_SECRET else PortableEmailField.KIND_TEXT)
            }
            return PasswordEntryInput(
                url = fields.value("url"),
                username = fields.value("username"),
                thumbnail = entry.getThumbnailName(),
                extraFields = extras
            )
        }

        fun fromAnyEntry(entry: Entry): PasswordEntryInput {
            if (supports(entry)) return fromEntry(entry)
            if (entry.isPasswordArchive()) {
                return PasswordEntryInput(
                    issuer = entry.getIssuer(),
                    label = entry.getLabel(),
                    thumbnail = entry.getThumbnailName(),
                    archiveMode = true,
                    archiveSizeBytes = entry.getSecret()?.size ?: 0
                )
            }
            require(entry.isPassword()) { "Unsupported entry type" }
            val fields = entry.getPasswordFields()
            val allCols = fields.columns().indices.map { idx ->
                val name = fields.columns()[idx]
                val isSecret = PasswordEditFieldPolicy.secret(name)
                PortableEmailField(
                    name = name,
                    value = if (isSecret) "" else fields.valueAt(idx),
                    kind = if (isSecret) PortableEmailField.KIND_SECRET else PortableEmailField.KIND_TEXT
                )
            }
            return PasswordEntryInput(
                issuer = entry.getIssuer(),
                label = entry.getLabel(),
                thumbnail = entry.getThumbnailName(),
                extraFields = allCols,
                customColumnsMode = true
            )
        }
    }
}
