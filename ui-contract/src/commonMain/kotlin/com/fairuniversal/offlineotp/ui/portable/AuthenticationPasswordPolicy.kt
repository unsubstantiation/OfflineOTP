package com.fairuniversal.offlineotp.ui.portable

/** Presentation baseline for setting an authentication password; native writes use the same rule. */
object AuthenticationPasswordPolicy {
    fun valid(value: String, repeated: String): Boolean =
        com.fairuniversal.offlineotp.domain.PasswordPairPolicy.valid(value, repeated,
            PortableInputBounds.MIN_PASSWORD_CHARS, PortableInputBounds.MAX_TEXT_CHARS, allowEmpty = false)
}
