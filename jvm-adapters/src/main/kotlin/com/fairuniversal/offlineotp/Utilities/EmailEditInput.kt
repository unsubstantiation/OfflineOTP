package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.domain.EmailEntryCodec
import com.fairuniversal.offlineotp.domain.EmailFieldDraft
import com.fairuniversal.offlineotp.domain.EmailIdentityDraft
import org.json.JSONArray
import org.json.JSONObject

/** Typed, lossless fields: imported extensions are editable without rebuilding a reduced account. */
data class EmailFieldInput(val name: String, val value: String, val kind: Kind) {
    enum class Kind { TEXT, NUMBER, BOOLEAN, OBJECT, ARRAY, NULL }
    override fun toString() = "EmailFieldInput(redacted)"
    companion object {
        fun fields(json: JSONObject): List<EmailFieldInput> = json.keys().asSequence().map { key ->
            val value = json.get(key)
            val kind = when (value) {
                JSONObject.NULL -> Kind.NULL
                is Boolean -> Kind.BOOLEAN
                is Number -> Kind.NUMBER
                is JSONObject -> Kind.OBJECT
                is JSONArray -> Kind.ARRAY
                else -> Kind.TEXT
            }
            EmailFieldInput(key, value.toString(), kind)
        }.toList()
        fun updated(fields: List<EmailFieldInput>, index: Int, value: String): List<EmailFieldInput> {
            val name = fields[index].name
            return fields.mapIndexed { i, old ->
                val linked = com.fairuniversal.offlineotp.domain.EmailFieldSync.linked(name, old.name, value) ?: old.value
                old.copy(value = if (i == index) value else linked)
            }
        }
    }
}

data class EmailEditInput(val issuer: String, val label: String, val hiddenLabel: String,
                          val thumbnail: String, val account: List<EmailFieldInput>, val identities: List<List<EmailFieldInput>>) {
    fun build(existing: Entry): Entry = VaultJson.edited(existing) { document ->
        fun drafts(fields: List<EmailFieldInput>) = fields.map { EmailFieldDraft(it.name, it.value, it.kind.name) }
        EmailEntryCodec().editFields(document, drafts(account), identities.map { EmailIdentityDraft(drafts(it)) },
            issuer, label, hiddenLabel, thumbnail).json
    }
    override fun toString() = "EmailEditInput(redacted)"
    companion object {
        fun fromEntry(entry: Entry): EmailEditInput {
            require(entry.isEmail())
            val email = entry.getEmailAccount()
            return EmailEditInput(entry.getIssuer(), entry.getLabel(), entry.getHiddenLabel(),
                entry.getThumbnailName(), EmailFieldInput.fields(email.account), email.identities.map { EmailFieldInput.fields(it) })
        }
    }
}
