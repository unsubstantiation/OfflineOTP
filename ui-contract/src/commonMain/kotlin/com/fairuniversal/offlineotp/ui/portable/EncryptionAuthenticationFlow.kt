package com.fairuniversal.offlineotp.ui.portable

enum class EncryptionAuthenticationResult { OK, CANCELED, FAILED }
class EncryptionAuthenticationDecision internal constructor(val generation: Long, val readKey: Boolean,
    val feedback: SecurityOperationText?)

/** Single-use picker handoff; persisted state contains a generation only, never keys or credentials. */
class EncryptionAuthenticationFlow {
    var pendingGeneration = -1L
        private set
    private var closed = false
    fun begin(generation: Long): Boolean {
        if (closed || generation < 0 || pendingGeneration >= 0) return false
        pendingGeneration = generation
        return true
    }
    fun restore(generation: Long, currentGeneration: Long) {
        if (!closed && pendingGeneration < 0 && generation >= 0 && generation == currentGeneration)
            pendingGeneration = generation
    }
    fun launchFailed() { pendingGeneration = -1 }
    fun consume(result: EncryptionAuthenticationResult, hasData: Boolean, currentGeneration: Long,
                authorized: Boolean): EncryptionAuthenticationDecision {
        val generation = pendingGeneration
        pendingGeneration = -1
        if (closed || generation < 0 || generation != currentGeneration || !authorized || result == EncryptionAuthenticationResult.CANCELED)
            return EncryptionAuthenticationDecision(generation, false, null)
        if (result != EncryptionAuthenticationResult.OK || !hasData)
            return EncryptionAuthenticationDecision(generation, false, SecurityOperationText.AUTH_FAILED)
        return EncryptionAuthenticationDecision(generation, true, null)
    }
    /** Only the requested password-encryption route may consume a derived key. */
    fun validKeyResult(method: String?, hasKey: Boolean): Boolean = method == VaultEncryptionMethod.PASSWORD.name && hasKey
    fun close() { closed = true; pendingGeneration = -1 }
}
