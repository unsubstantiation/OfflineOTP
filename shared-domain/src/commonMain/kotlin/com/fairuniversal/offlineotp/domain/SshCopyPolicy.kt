package com.fairuniversal.offlineotp.domain

/** The explicitly selected SSH value; labels never determine which secret is copied. */
enum class SshCopyField { PUBLIC_KEY, PRIVATE_KEY, PASSWORD }

/**
 * Which SSH values an entry offers for copy, in what order, and which stored material each choice
 * carries. This is the same chooser policy the email credentials have in [EmailCopyPolicy]: one
 * owner, so the Android field picker, the desktop copy menu and the common copy surface cannot
 * offer different rows for the same entry.
 *
 * Presence is "the stored material is non-empty" — never trimmed or blank-stripped: a stored value
 * of spaces is still the stored value, and only entry validation decides what can be stored. The
 * order is public key, private key, connection password. A host renders its own localized labels
 * for each choice and resolves the selected field against fresh entry/session state only at its
 * own clipboard boundary.
 */
object SshCopyPolicy {
    fun fields(publicKey: String, privateKey: String, password: String): List<SshCopyField> =
        fields(publicKey.isNotEmpty(), privateKey.isNotEmpty(), password.isNotEmpty())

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
