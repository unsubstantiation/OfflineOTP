package com.fairuniversal.offlineotp.ui.portable

enum class AuthenticationMethod { NONE, PASSWORD, DEVICE }
enum class AuthenticationSelectionAction { PASSWORD_ENTRY, DISABLE, DEVICE }
enum class AuthenticationSelectionText(val fallback: String) {
    TITLE("Authentication"), CONFIRM("OK"), CANCEL("Cancel"),
    PASSWORD_REQUIRED("Password encryption requires password authentication."),
    DEVICE_NOT_SECURE("Set up a secure device lock before enabling device authentication."),
    UNAVAILABLE("Could not read authentication settings. Please try again.")
}

interface AuthenticationSelectionPort {
    fun generation(): Long
    fun authorized(): Boolean
    fun current(): AuthenticationMethod
    fun passwordEncryption(): Boolean
    fun deviceSecure(): Boolean
    /** Translations keyed by semantics; native catalog order cannot choose the method. */
    fun labels(): Map<AuthenticationMethod, String>?
}

/** Shared selection/admission and next-step decision; no secrets or native tasks live here. */
class AuthenticationSelectionFlow(private val port: AuthenticationSelectionPort,
    private val words: (AuthenticationSelectionText) -> String = { it.fallback }) {
    private val generation = port.generation()
    private val encryption = port.passwordEncryption()
    val methods = AuthenticationMethod.entries.toList()
    private val labels = port.labels()?.toMap()
    val available = labels != null && labels.keys == methods.toSet() && labels.values.all { it.isNotBlank() }
    val items = if (available) methods.map { labels!!.getValue(it) } else emptyList()
    var selectedIndex = methods.indexOf(port.current())
        private set
    var error = ""
        private set
    private var closed = false
    var submitting = false
        private set
    fun text(word: AuthenticationSelectionText) = words(word)
    private fun live() = port.authorized() && !closed && port.generation() == generation

    fun submit(index: Int): AuthenticationSelectionAction? {
        if (!available || closed || submitting || index !in methods.indices) return null
        submitting = true
        try {
            if (!live()) return null
            selectedIndex = index
            error = ""
            val currentEncryption = try { port.passwordEncryption() } catch (_: Exception) {
                if (live()) error = text(AuthenticationSelectionText.UNAVAILABLE)
                return null
            }
            if (!live() || encryption != currentEncryption) return null
            val method = methods[index]
            if (encryption && method != AuthenticationMethod.PASSWORD) {
                error = text(AuthenticationSelectionText.PASSWORD_REQUIRED)
                return null
            }
            if (method == AuthenticationMethod.DEVICE) {
                val secure = try { port.deviceSecure() } catch (_: Exception) { false }
                if (!live()) return null
                if (!secure) { error = text(AuthenticationSelectionText.DEVICE_NOT_SECURE); return null }
            }
            val action = when (method) {
                AuthenticationMethod.NONE -> AuthenticationSelectionAction.DISABLE
                AuthenticationMethod.PASSWORD -> AuthenticationSelectionAction.PASSWORD_ENTRY
                AuthenticationMethod.DEVICE -> AuthenticationSelectionAction.DEVICE
            }
            closed = true
            return action
        } finally { submitting = false }
    }
    fun close() { closed = true }
}
