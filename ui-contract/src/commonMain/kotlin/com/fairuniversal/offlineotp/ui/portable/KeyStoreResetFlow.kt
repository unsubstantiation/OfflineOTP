package com.fairuniversal.offlineotp.ui.portable

interface KeyStoreResetPort {
    fun generation(): Long
    fun authorized(): Boolean
    fun specialFeaturesEnabled(): Boolean
    fun encryption(): VaultEncryptionMethod
}

enum class KeyStoreResetText(val fallback: String) {
    TITLE("Clear the KeyStore?"),
    PASSWORD_WARNING("Clearing the KeyStore can fix some problems. With Password encryption you should not lose data, but keep a backup. Clear the KeyStore?"),
    DEVICE_WARNING("Clearing the KeyStore can fix some problems. With Android KeyStore encryption you will lose all accounts. Keep a backup. Clear the KeyStore?"),
    CONFIRM("OK"), CANCEL("Cancel"),
    UNAVAILABLE("Settings changed or are unavailable. Close this confirmation and try again.")
}

/** Issues one explicit reset handoff; common presentation never invokes destructive OS effects. */
class KeyStoreResetFlow(private val port: KeyStoreResetPort,
    private val words: (KeyStoreResetText) -> String = { it.fallback }) {
    private val generation = port.generation()
    private val originalEncryption = port.encryption()
    val available = try { port.specialFeaturesEnabled() } catch (_: Exception) { false }
    val warning: String get() = text(if (originalEncryption == VaultEncryptionMethod.PASSWORD)
        KeyStoreResetText.PASSWORD_WARNING else KeyStoreResetText.DEVICE_WARNING)
    private var closed = false
    var submitting = false
        private set
    var error = ""
        private set
    fun text(word: KeyStoreResetText) = words(word)
    private fun live() = port.authorized() && !closed && port.generation() == generation
    fun confirm(): Boolean {
        if (!available || closed || submitting) return false
        submitting = true
        try {
            if (!live()) return false
            val eligible = try {
                port.specialFeaturesEnabled() && port.encryption() == originalEncryption
            } catch (_: Exception) { false }
            if (!live()) return false
            if (!eligible) { error = text(KeyStoreResetText.UNAVAILABLE); return false }
            closed = true
            return true
        } finally { submitting = false }
    }
    fun close() { closed = true }
}
