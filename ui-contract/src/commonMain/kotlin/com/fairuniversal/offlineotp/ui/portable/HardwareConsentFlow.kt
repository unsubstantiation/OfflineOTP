package com.fairuniversal.offlineotp.ui.portable

enum class HardwareConsentKind { ADVANCE_COUNTER, ENROLL_UNLOCK, REMOVE_UNLOCK }
interface HardwareConsentPort {
    fun generation(): Long
    fun authorized(): Boolean
    fun accountRevision(): Long
    fun passwordAuthentication(): Boolean
    fun passwordEncryption(): Boolean
}

/** Single-use operation consent. Native key/PIN material never enters this state machine. */
class HardwareConsentFlow(val kind: HardwareConsentKind, private val port: HardwareConsentPort,
    private val words: (HardwareConsentText) -> String = { it.fallback }) {
    private val generation = port.generation()
    private val revision = port.accountRevision()
    private var closed = false
    private var busy = false
    val available: Boolean = eligible()
    fun text(word: HardwareConsentText) = words(word)
    val title: String get() = text(when (kind) {
        HardwareConsentKind.ENROLL_UNLOCK -> HardwareConsentText.ENROLL_TITLE
        HardwareConsentKind.REMOVE_UNLOCK -> HardwareConsentText.REMOVE_TITLE
        HardwareConsentKind.ADVANCE_COUNTER -> HardwareConsentText.TITLE
    })
    val warning: String get() = text(when (kind) {
        HardwareConsentKind.ENROLL_UNLOCK -> HardwareConsentText.ENROLL_WARNING
        HardwareConsentKind.REMOVE_UNLOCK -> HardwareConsentText.REMOVE_WARNING
        HardwareConsentKind.ADVANCE_COUNTER -> HardwareConsentText.ADVANCE_WARNING
    })
    private fun eligible(): Boolean = try {
        kind != HardwareConsentKind.ENROLL_UNLOCK || (port.passwordAuthentication() && port.passwordEncryption())
    } catch (_: Exception) { false }
    fun confirm(): Boolean {
        if (!available || closed || busy) return false
        busy = true
        try {
            val accepted = try {
                val authorized = port.authorized()
                val sameAccount = kind != HardwareConsentKind.ADVANCE_COUNTER || port.accountRevision() == revision
                val eligible = eligible()
                authorized && sameAccount && eligible && port.generation() == generation && !closed
            } catch (_: Exception) { false }
            if (!accepted) return false
            closed = true
            return true
        } finally { busy = false }
    }
    fun close() { closed = true }
}
