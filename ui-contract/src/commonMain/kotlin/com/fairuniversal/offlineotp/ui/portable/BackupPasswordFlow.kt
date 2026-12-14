package com.fairuniversal.offlineotp.ui.portable

interface BackupPasswordPort {
    fun generation(): Long
    fun authorized(): Boolean
    /** Wrap and atomically persist; an empty value clears the separate credential. */
    fun save(value: String): Boolean
}

enum class BackupPasswordText(val fallback: String) {
    TITLE("Backup password"), DESCRIPTION("Set a separate password for backup exports."),
    PASSWORD("Password"), CONFIRMATION("Confirm password"), SHOW("Show password"), HIDE("Hide password"),
    SAVE("OK"), CANCEL("Cancel"), SAVE_FAILED("Could not save settings. Please try again.")
}

/** No minimum: an empty matching pair intentionally clears the separate backup password. */
object BackupPasswordPolicy {
    fun valid(value: String, repeated: String): Boolean =
        com.fairuniversal.offlineotp.domain.PasswordPairPolicy.valid(value, repeated,
            minimum = 0, maximum = PortableInputBounds.MAX_TEXT_CHARS, allowEmpty = true)
}

/** Shared admission/retry/completion; the caller retains ephemeral fields only until completion. */
class BackupPasswordFlow(private val port: BackupPasswordPort,
                         private val words: (BackupPasswordText) -> String = { it.fallback }) {
    private val generation = port.generation()
    private var closed = false
    var submitting = false
        private set
    var error = ""
        private set
    fun text(word: BackupPasswordText): String = words(word)
    private fun live(): Boolean = port.authorized() && !closed && port.generation() == generation
    fun submit(value: String, repeated: String): Boolean {
        if (closed || submitting || !BackupPasswordPolicy.valid(value, repeated)) return false
        submitting = true
        try {
            if (!live()) return false
            error = ""
            val saved = try { port.save(value) } catch (_: Exception) { false }
            if (!live()) return false
            if (!saved) { error = text(BackupPasswordText.SAVE_FAILED); return false }
            closed = true
            return true
        } finally { submitting = false }
    }
    fun close() { closed = true }
}
