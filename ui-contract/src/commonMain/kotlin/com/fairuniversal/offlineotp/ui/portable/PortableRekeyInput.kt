package com.fairuniversal.offlineotp.ui.portable

/** Same admission for presentation and direct capability callers. No submitted values enter errors. */
object PortableRekeyInput {
    const val MIN_PASSWORD_CHARS = 6
    const val MAX_PASSWORD_CHARS = 1024
    const val RECOVERY_MESSAGE = "Password change did not report success. Try your current password, then the new password if necessary. Preserve the vault and backup files if neither works; do not create a replacement vault."
    fun recoveryMessage(): String = RECOVERY_MESSAGE
    fun validationError(current: String, next: String, confirmation: String): String? = when {
        current.isEmpty() -> "Enter the current vault password."
        current.length > MAX_PASSWORD_CHARS -> "Use at most $MAX_PASSWORD_CHARS characters."
        next.length < MIN_PASSWORD_CHARS -> "Use at least $MIN_PASSWORD_CHARS characters."
        next.length > MAX_PASSWORD_CHARS -> "Use at most $MAX_PASSWORD_CHARS characters."
        next != confirmation -> "The two passwords do not match."
        next == current -> "Choose a different new password."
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
