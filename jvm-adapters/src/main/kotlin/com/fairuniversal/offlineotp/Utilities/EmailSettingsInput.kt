package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.domain.EmailAddedIdentityDraft
import com.fairuniversal.offlineotp.domain.EmailConnectionDraft
import com.fairuniversal.offlineotp.domain.EmailEntryCodec
import com.fairuniversal.offlineotp.domain.EmailSenderDraft
import org.json.JSONObject
import java.util.UUID

/** Only explicitly editable transport metadata. Never contains stored passwords/tokens. */
data class EmailConnectionInput(val host: String, val port: String, val encryption: Int, val username: String, val authentication: String? = null) {
    internal fun draft() = EmailConnectionDraft(host, port, encryption, username, authentication)
    override fun toString() = "EmailConnectionInput(redacted)"
    companion object {
        internal fun from(json: JSONObject) = EmailConnectionInput(json.optString("host").orEmpty(), json.optInt("port").toString(),
            if (json.has("encryption")) json.optInt("encryption") else if (json.optBoolean("starttls")) 1 else 0,
            json.optString("user").orEmpty(), json.optInt("auth_type", 0).toString())
    }
}

/** Existing identity metadata only; credentials and authentication mode are never included. */
data class EmailIdentityInput(val name: String, val address: String) {
    internal fun draft() = EmailSenderDraft(name, address)
    override fun toString() = "EmailIdentityInput(redacted)"
}

/** Newly created outgoing SMTP identity staged inside [EmailSettingsInput]. */
data class AddedEmailIdentityInput(
    val identity: EmailIdentityInput,
    val connection: EmailConnectionInput,
    val password: String = ""
) {
    fun withoutSecret(): AddedEmailIdentityInput = copy(password = "")

    internal fun draft() = EmailAddedIdentityDraft(identity.draft(), connection.draft(), password, UUID.randomUUID().toString())

    override fun toString() = "AddedEmailIdentityInput(redacted)"
}

data class EmailSettingsInput(val protocol: Int, val incoming: EmailConnectionInput, val outgoing: List<EmailConnectionInput>,
                              val identities: List<EmailIdentityInput>? = null, val accountName: String? = null,
                              val removedIdentities: Set<Int> = emptySet(),
                              val removableIdentities: Set<Int> = emptySet(),
                              val primaryIdentityIndex: Int? = null,
                              val addedIdentities: List<AddedEmailIdentityInput> = emptyList()) {
    fun withoutSecrets(): EmailSettingsInput = copy(addedIdentities = addedIdentities.map { it.withoutSecret() })

    fun build(existing: Entry): Entry = VaultJson.edited(existing) { document ->
        EmailEntryCodec().settings(document, protocol, incoming.draft(), outgoing.map { it.draft() }, identities?.map { it.draft() },
            accountName, removedIdentities.toList(), primaryIdentityIndex, addedIdentities.map { it.draft() }).json
    }
    override fun toString() = "EmailSettingsInput(redacted)"
    companion object {
        const val MAX_IDENTITIES: Int = 16

        fun fromEntry(entry: Entry): EmailSettingsInput {
            require(entry.isEmail())
            val account = entry.getEmailAccount()
            val protocol = if (account.account.has("protocol")) account.account.optInt("protocol") else if (account.account.optBoolean("pop")) 1 else 0
            return EmailSettingsInput(protocol, EmailConnectionInput.from(account.account), account.identities.map { EmailConnectionInput.from(it) },
                account.identities.map { EmailIdentityInput(it.optString("name").orEmpty(), it.optString("email").orEmpty()) }, account.account.optString("name").orEmpty(),
                removableIdentities = account.identities.indices.filter { it > 0 && !account.identities[it].optBoolean("primary") }.toSet())
        }
    }
}
