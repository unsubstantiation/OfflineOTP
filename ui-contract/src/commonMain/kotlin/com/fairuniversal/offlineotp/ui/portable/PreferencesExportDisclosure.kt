package com.fairuniversal.offlineotp.ui.portable

interface PreferencesExportDisclosurePort {
    fun generation(): Long
    fun authorized(): Boolean
    fun canExportSavedPassword(): Boolean
}

/** Shared warning composition and session-bound, explicitly opt-in consent. */
class PreferencesExportDisclosure(private val port: PreferencesExportDisclosurePort,
    question: String, explanation: String) {
    private val generation = port.generation()
    val detail = listOf(question, explanation).filter { it.isNotBlank() }.joinToString("\n\n")
    val allowBackupPassword = try { port.canExportSavedPassword() } catch (_: Exception) { false }
    private var closed = false
    private var submitting = false
    fun confirm(includeSavedPassword: Boolean): Boolean? {
        if (closed || submitting) return null
        submitting = true
        try {
            if (!port.authorized() || closed || port.generation() != generation) return null
            val capable = try { port.canExportSavedPassword() } catch (_: Exception) { false }
            if (!port.authorized() || closed || port.generation() != generation) return null
            // Never silently downgrade a user's explicit secret-export request after capability loss.
            if (includeSavedPassword && (!allowBackupPassword || !capable)) return null
            closed = true
            return includeSavedPassword && allowBackupPassword && capable
        } finally { submitting = false }
    }
    fun close() { closed = true }
}
