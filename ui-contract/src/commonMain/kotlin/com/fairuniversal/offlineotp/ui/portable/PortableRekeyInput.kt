package com.fairuniversal.offlineotp.ui.portable

/** Same admission for presentation and direct capability callers. No submitted values enter errors. */
object PortableRekeyInput {
    const val MIN_PASSWORD_CHARS = PortableInputBounds.MIN_PASSWORD_CHARS
    const val MAX_PASSWORD_CHARS = PortableInputBounds.MAX_TEXT_CHARS

    /** English defaults, for a caller that has no host value to hand in (the Swift bridge among them). */
    fun recoveryMessage(): String = recoveryMessage(VaultControllerStrings())

    fun recoveryMessage(strings: VaultControllerStrings): String = strings.rekeyRecovery

    fun validationError(current: String, next: String, confirmation: String): String? =
        validationError(current, next, confirmation, VaultControllerStrings())

    fun validationError(current: String, next: String, confirmation: String,
                        strings: VaultControllerStrings): String? = when {
        current.isEmpty() -> strings.rekeyCurrentPassword
        current.length > MAX_PASSWORD_CHARS -> strings.passwordTooLong(MAX_PASSWORD_CHARS.toLong())
        com.fairuniversal.offlineotp.domain.UnicodeSurrogates.hasUnpairedSurrogates(current) ||
            com.fairuniversal.offlineotp.domain.UnicodeSurrogates.hasUnpairedSurrogates(next) ->
            strings.passwordBrokenCharacter
        next.length < MIN_PASSWORD_CHARS -> strings.passwordTooShort(MIN_PASSWORD_CHARS.toLong())
        next.length > MAX_PASSWORD_CHARS -> strings.passwordTooLong(MAX_PASSWORD_CHARS.toLong())
        next != confirmation -> strings.rekeyPasswordsDiffer
        next == current -> strings.rekeyPasswordReused
        else -> null
    }
}

class PortableRekeyCredentials internal constructor(val current: String, val next: String) {
    override fun toString() = "PortableRekeyCredentials(redacted)"
}
class PortableRekeyRequest internal constructor(current: String, next: String, generation: Long) :
    PortableSubmitRequest("passwordChange", generation) {
    private var credentials: PortableRekeyCredentials? = PortableRekeyCredentials(current, next)
    internal var executing = false
        private set
    /** This handoff starts synchronous capability execution, not an asynchronous lease. */
    fun takeCredentials(): PortableRekeyCredentials? = credentials.also {
        credentials = null
        if (it != null) executing = true
    }
    internal override fun discard() { credentials = null; executing = false }
}
class PortableRekeyCompletion(val accepted: Boolean, val closeSurface: Boolean, val message: String,
    val invalidateRememberedBackups: Boolean)
