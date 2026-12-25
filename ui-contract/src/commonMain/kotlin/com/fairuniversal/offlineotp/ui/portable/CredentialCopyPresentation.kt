package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.EntryKindPolicy

enum class CredentialCopyRoute {
    UNAVAILABLE, TOKEN, NOTE, PASSWORD, USERNAME, PASSWORD_CHOOSER, SSH_CHOOSER, EMAIL_CHOOSER;
    val immediate: Boolean get() = this in setOf(TOKEN, NOTE, PASSWORD, USERNAME)
}

/** Metadata only: native adapters extract the selected value at use time. SSH/email always offer
 * their field chooser; a browser credential with exactly one populated field copies that field.
 * Archives/unknown kinds never fall through to token copy.
 */
object CredentialCopyPresentation {
    fun route(kind: String, hasPassword: Boolean, hasUsername: Boolean, hasNote: Boolean): CredentialCopyRoute = when (kind) {
        "NOTE" -> if (hasNote) CredentialCopyRoute.NOTE else CredentialCopyRoute.UNAVAILABLE
        "SSH_KEY" -> CredentialCopyRoute.SSH_CHOOSER
        "EMAIL" -> CredentialCopyRoute.EMAIL_CHOOSER
        "PASSWORD" -> when {
            hasPassword && hasUsername -> CredentialCopyRoute.PASSWORD_CHOOSER
            hasPassword -> CredentialCopyRoute.PASSWORD
            hasUsername -> CredentialCopyRoute.USERNAME
            else -> CredentialCopyRoute.UNAVAILABLE
        }
        else -> if (EntryKindPolicy.isOtp(kind)) CredentialCopyRoute.TOKEN else CredentialCopyRoute.UNAVAILABLE
    }
}
