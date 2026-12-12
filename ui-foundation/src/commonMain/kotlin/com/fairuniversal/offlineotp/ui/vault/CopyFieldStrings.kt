package com.fairuniversal.offlineotp.ui.vault

/** Semantic field kinds cross adapters without credential values or platform database types. */
enum class CopyFieldKind {
    TOKEN_OR_NOTE, ACCOUNT, ENTRY_PASSWORD, PASSWORD, PASSWORD_USERNAME, SSH_PUBLIC_KEY,
    SSH_PRIVATE_KEY, SSH_PASSWORD, EMAIL_INCOMING_PASSWORD, EMAIL_OUTGOING_PASSWORD
}

class CopyFieldStrings(
    val tokenOrNote: String = "Code or note",
    val account: String = "Account",
    val password: String = "Password",
    val username: String = "Username",
    val publicKey: String = "Public key",
    val privateKey: String = "Private key",
    val connectionPassword: String = "Connection password",
    val incomingPassword: String = "Incoming password",
    val outgoingPassword: String = "Outgoing password"
) {
    fun label(kind: CopyFieldKind): String = when (kind) {
        CopyFieldKind.TOKEN_OR_NOTE -> tokenOrNote
        CopyFieldKind.ACCOUNT -> account
        CopyFieldKind.ENTRY_PASSWORD, CopyFieldKind.PASSWORD -> password
        CopyFieldKind.PASSWORD_USERNAME -> username
        CopyFieldKind.SSH_PUBLIC_KEY -> publicKey
        CopyFieldKind.SSH_PRIVATE_KEY -> privateKey
        CopyFieldKind.SSH_PASSWORD -> connectionPassword
        CopyFieldKind.EMAIL_INCOMING_PASSWORD -> incomingPassword
        CopyFieldKind.EMAIL_OUTGOING_PASSWORD -> outgoingPassword
    }
}
