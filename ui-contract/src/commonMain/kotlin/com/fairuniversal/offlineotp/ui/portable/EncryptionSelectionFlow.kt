package com.fairuniversal.offlineotp.ui.portable

enum class VaultEncryptionMethod { KEYSTORE, PASSWORD }
enum class EncryptionSelectionStage { CHOOSE, CONFIRM }
enum class EncryptionSelectionAction { UNCHANGED, AUTHENTICATE_PASSWORD, DEVICE_KEY }
enum class EncryptionSelectionText(val fallback: String) {
    TITLE("Encryption"), WARNING_TITLE("Warning"),
    WARNING("OfflineOTP will change the database encryption. Keep a backup before continuing."),
    PORTABLE("Portable vaults require password recovery. Use biometrics or a security key for local quick unlock; the vault cannot be changed to device-only encryption."),
    PASSWORD_AUTH_REQUIRED("Set Authentication to Password first."),
    PASSWORD_REQUIRED("Set a password before changing the encryption."),
    UNAVAILABLE("Could not read encryption settings. Please try again."),
    CONFIRM("OK"), CANCEL("Cancel")
}

interface EncryptionSelectionPort {
    fun generation(): Long
    fun authorized(): Boolean
    fun current(): VaultEncryptionMethod
    fun portableVault(): Boolean
    fun passwordAuthentication(): Boolean
    fun hasPassword(): Boolean
    fun labels(): Map<VaultEncryptionMethod, String>?
}

/** One common lifetime owns choice and explicit warning consent; no key/password crosses it. */
class EncryptionSelectionFlow(private val port: EncryptionSelectionPort,
    private val words: (EncryptionSelectionText) -> String = { it.fallback }) {
    private val generation = port.generation()
    private val original = port.current()
    private val portableAtOpen = port.portableVault()
    val methods = VaultEncryptionMethod.entries.toList()
    private val labels = port.labels()?.toMap()
    val available = labels != null && labels.keys == methods.toSet() && labels.values.all { it.isNotBlank() }
    val items = if (available) methods.map { labels!!.getValue(it) } else emptyList()
    val enabledIndices = methods.indices.filter { !portableAtOpen || methods[it] == VaultEncryptionMethod.PASSWORD }.toSet()
    val introduction: String get() = if (portableAtOpen) text(EncryptionSelectionText.PORTABLE) else ""
    var selectedIndex = methods.indexOf(original)
        private set
    var stage = EncryptionSelectionStage.CHOOSE
        private set
    var error = ""
        private set
    var submitting = false
        private set
    private var closed = false
    fun text(word: EncryptionSelectionText) = words(word)
    private fun live() = port.authorized() && !closed && port.generation() == generation

    /** Rechecked both before showing the warning and before consuming its consent. */
    private fun eligible(method: VaultEncryptionMethod): Boolean {
        try {
            val current = port.current()
            val portable = port.portableVault()
            if (!live() || current != original) return false
            if (portable && method != VaultEncryptionMethod.PASSWORD) {
                error = text(EncryptionSelectionText.PORTABLE); return false
            }
            if (method == VaultEncryptionMethod.PASSWORD) {
                val passwordAuth = port.passwordAuthentication()
                if (!live()) return false
                if (!passwordAuth) { error = text(EncryptionSelectionText.PASSWORD_AUTH_REQUIRED); return false }
                val password = port.hasPassword()
                if (!live()) return false
                if (!password) { error = text(EncryptionSelectionText.PASSWORD_REQUIRED); return false }
            }
            return live()
        } catch (_: Exception) {
            if (live()) error = text(EncryptionSelectionText.UNAVAILABLE)
            return false
        }
    }

    fun submit(index: Int): EncryptionSelectionAction? {
        if (!available || closed || submitting || stage != EncryptionSelectionStage.CHOOSE || index !in enabledIndices) return null
        submitting = true
        try {
            if (!live()) return null
            error = ""; selectedIndex = index
            if (methods[index] == original) { closed = true; return EncryptionSelectionAction.UNCHANGED }
            if (!eligible(methods[index])) return null
            stage = EncryptionSelectionStage.CONFIRM
            return null
        } finally { submitting = false }
    }

    fun confirm(): EncryptionSelectionAction? {
        if (closed || submitting || stage != EncryptionSelectionStage.CONFIRM) return null
        submitting = true
        try {
            if (!live()) return null
            error = ""
            val method = methods[selectedIndex]
            if (!eligible(method)) return null
            closed = true
            return if (method == VaultEncryptionMethod.PASSWORD) EncryptionSelectionAction.AUTHENTICATE_PASSWORD
                else EncryptionSelectionAction.DEVICE_KEY
        } finally { submitting = false }
    }
    fun close() { closed = true }
}
