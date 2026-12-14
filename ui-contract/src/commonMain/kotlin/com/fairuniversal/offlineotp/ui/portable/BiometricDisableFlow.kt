package com.fairuniversal.offlineotp.ui.portable

/** OS credential/key deletion belongs to the adapter; no enrollment capability is exposed. */
interface BiometricDisablePort {
    fun generation(): Long
    fun authorized(): Boolean
    fun enabled(): Boolean
    fun disable(): Boolean
}

enum class BiometricDisableText(val fallback: String) {
    TITLE("Disable Biometric Unlock"),
    WARNING("Require the vault password instead of biometric unlock on this device?"),
    CONFIRM("OK"), CANCEL("Cancel"),
    FAILED("Could not save settings. Please try again."), COMPLETE("Biometric unlock is off.")
}

/** Common confirmation, opening-session admission, retry and single-use completion. */
class BiometricDisableFlow(private val port: BiometricDisablePort,
                           private val words: (BiometricDisableText) -> String = { it.fallback }) {
    private val generation = port.generation()
    val available = try { port.enabled() } catch (_: Exception) { false }
    private var closed = false
    var submitting = false
        private set
    var error = ""
        private set
    fun text(word: BiometricDisableText): String = words(word)
    private fun live() = port.authorized() && !closed && port.generation() == generation
    fun confirm(): Boolean {
        if (!available || closed || submitting) return false
        submitting = true
        try {
            if (!live()) return false
            error = ""
            // Always retry deletion, even if a prior partial failure already disabled the toggle.
            val saved = try { port.disable() } catch (_: Exception) { false }
            if (!live()) return false
            if (!saved) { error = text(BiometricDisableText.FAILED); return false }
            closed = true
            return true
        } finally { submitting = false }
    }
    fun close() { closed = true }
}
