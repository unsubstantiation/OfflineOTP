package com.fairuniversal.offlineotp.ui.portable

interface AuthenticationPasswordEntryPort {
    fun generation(): Long
    fun authorized(): Boolean
}

enum class AuthenticationPasswordEntryText(val fallback: String) {
    TITLE("Authentication"), DESCRIPTION("Password"), PASSWORD("Password"), CONFIRMATION("Confirm password"),
    SHOW("Show password"), HIDE("Hide password"), CONFIRM("OK"), CANCEL("Cancel")
}

/** Admission only: a successful handoff consumes the form before invoking native credential work. */
class AuthenticationPasswordEntry(private val port: AuthenticationPasswordEntryPort,
    private val words: (AuthenticationPasswordEntryText) -> String = { it.fallback }) {
    private val generation = port.generation()
    private var closed = false
    private var submitting = false
    fun text(word: AuthenticationPasswordEntryText) = words(word)
    fun admit(value: String, repeated: String): Boolean {
        if (closed || submitting || !AuthenticationPasswordPolicy.valid(value, repeated)) return false
        submitting = true
        try {
            if (!port.authorized() || closed || generation != port.generation()) return false
            closed = true
            return true
        } finally { submitting = false }
    }
    fun close() { closed = true }
}
