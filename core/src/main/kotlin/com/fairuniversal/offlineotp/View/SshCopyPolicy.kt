package com.fairuniversal.offlineotp.View

/**
 * JVM vocabulary for Android's native SSH field picker. The chooser rules — which values an entry
 * offers, in what order, and which stored material each choice carries — live in
 * `com.fairuniversal.offlineotp.domain.SshCopyPolicy`, the same owner the desktop copy menu and the
 * common copy surface use; this facade only keeps the Android call sites' imports stable.
 */
typealias SshCopyField = com.fairuniversal.offlineotp.domain.SshCopyField

object SshCopyPolicy {
    /** Offerable choices for stored material; presence is the shared policy's non-empty rule. */
    @JvmStatic
    fun fields(publicKey: String, privateKey: String, password: String): List<SshCopyField> =
        com.fairuniversal.offlineotp.domain.SshCopyPolicy.fields(publicKey, privateKey, password)

    /** Offerable choices from already-computed presence facts (e.g. a host presence flag). */
    @JvmStatic
    fun fields(hasPublicKey: Boolean, hasPrivateKey: Boolean, hasPassword: Boolean): List<SshCopyField> =
        com.fairuniversal.offlineotp.domain.SshCopyPolicy.fields(hasPublicKey, hasPrivateKey, hasPassword)

    /** The selected field's stored material; a label never decides which secret is copied. */
    @JvmStatic
    fun value(field: SshCopyField, publicKey: String, privateKey: String, password: String): String =
        com.fairuniversal.offlineotp.domain.SshCopyPolicy.value(field, publicKey, privateKey, password)
}
