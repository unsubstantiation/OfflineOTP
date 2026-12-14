package com.fairuniversal.offlineotp.View

/** The explicitly selected SSH value; labels never determine which secret is copied. */
enum class SshCopyField { PUBLIC_KEY, PRIVATE_KEY, PASSWORD }

/** Pure chooser policy used by Android's native field picker. */
object SshCopyPolicy {
    fun fields(hasPublicKey: Boolean, hasPrivateKey: Boolean, hasPassword: Boolean): List<SshCopyField> = buildList {
        if (hasPublicKey) add(SshCopyField.PUBLIC_KEY)
        if (hasPrivateKey) add(SshCopyField.PRIVATE_KEY)
        if (hasPassword) add(SshCopyField.PASSWORD)
    }

    fun value(field: SshCopyField, publicKey: String, privateKey: String, password: String): String = when (field) {
        SshCopyField.PUBLIC_KEY -> publicKey
        SshCopyField.PRIVATE_KEY -> privateKey
        SshCopyField.PASSWORD -> password
    }
}
