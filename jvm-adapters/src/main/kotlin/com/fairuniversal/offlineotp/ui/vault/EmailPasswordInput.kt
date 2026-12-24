package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.domain.EmailEntryCodec

/** Edit-only credentials. Blank means preserve, never implicit deletion. No stored secret seeds. */
data class EmailPasswordInput(val incoming: String = "", val outgoing: List<String> = emptyList()) {
    fun build(existing: Entry): Entry = VaultJson.edited(existing) { document ->
        EmailEntryCodec().passwords(document, incoming, outgoing).json
    }
    fun withoutSecrets() = EmailPasswordInput(outgoing = List(outgoing.size) { "" })
    override fun toString() = "EmailPasswordInput(redacted)"
    companion object {
        fun fromEntry(entry: Entry): EmailPasswordInput {
            require(entry.isEmail())
            return EmailPasswordInput(outgoing = List(entry.getEmailAccount().identities.size) { "" })
        }
    }
}
