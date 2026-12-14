package com.fairuniversal.offlineotp.ui.portable

enum class HardwareSeedCopyStage { SELECT, CONFIRM, WRITING, COPIED, FAILED, NO_KEY }
enum class HardwareSeedCopyOutcome { COPIED, NO_KEY, UNCERTAIN }

/** One explicit, generation-bound seed disclosure. Native adapters supply identity/eligibility
 * facts and own detached seed material. No retry follows an uncertain device write. */
class HardwareSeedCopyFlow(private val generation: Long, private val candidateCount: Int) {
    var phase: HardwareSeedCopyStage = HardwareSeedCopyStage.SELECT
        private set
    var selected: Int = -1
        private set
    val busy: Boolean get() = !closed && phase == HardwareSeedCopyStage.WRITING
    private var checking = false
    private var closed = false
    private var started = false
    private fun live(port: HardwareCommandAuthority): Boolean = try {
        port.authorized() && port.generation() == generation && !closed
    } catch (_: Exception) { false }

    fun select(port: HardwareCommandAuthority, index: Int): Boolean {
        if (closed || checking || phase !in setOf(HardwareSeedCopyStage.SELECT, HardwareSeedCopyStage.CONFIRM) || index !in 0 until candidateCount) return false
        checking = true
        try {
            if (!live(port)) return false
            selected = index; phase = HardwareSeedCopyStage.CONFIRM
            return true
        } finally { checking = false }
    }

    fun beginWrite(port: HardwareCommandAuthority, passwordLength: Int, consent: Boolean): Boolean {
        if (closed || checking || phase != HardwareSeedCopyStage.CONFIRM || !consent ||
            passwordLength !in 0..PortableInputBounds.MAX_TEXT_CHARS) return false
        checking = true
        try {
            if (!live(port)) return false
            phase = HardwareSeedCopyStage.WRITING
            return true
        } finally { checking = false }
    }

    /** Native key/entry snapshot must still be current after extraction and before transport. */
    fun start(port: HardwareCommandAuthority): Boolean {
        if (closed || checking || !busy || started) return false
        checking = true
        try {
            if (!live(port)) {
                if (!closed) phase = HardwareSeedCopyStage.FAILED
                return false
            }
            started = true
            return true
        } finally { checking = false }
    }

    fun complete(port: HardwareCommandAuthority, outcome: HardwareSeedCopyOutcome): Boolean {
        if (closed || checking || !busy || (outcome == HardwareSeedCopyOutcome.COPIED && !started)) return false
        checking = true
        try {
            if (!live(port)) {
                if (!closed) phase = HardwareSeedCopyStage.FAILED
                return false
            }
            // Snapshot/worker startup failures are uncertain too; never silently re-offer consent.
            phase = when (outcome) {
                HardwareSeedCopyOutcome.COPIED -> HardwareSeedCopyStage.COPIED
                HardwareSeedCopyOutcome.NO_KEY -> HardwareSeedCopyStage.NO_KEY
                HardwareSeedCopyOutcome.UNCERTAIN -> HardwareSeedCopyStage.FAILED
            }
            return true
        } finally { checking = false }
    }

    fun completionMessage(nativeError: String?, words: VaultHardwareStrings): String? =
        HardwareSeedCopyPresentation.message(phase, null, words.seedDone,
            nativeError ?: words.seedUncertain, words.noKeyFound)

    fun close(words: VaultHardwareStrings): String? {
        val warning = if (busy) words.seedUncertain else null
        closed = true
        return warning
    }
}

/** One stage-to-feedback decision for native result adapters and the common progress renderer. */
object HardwareSeedCopyPresentation {
    fun message(phase: HardwareSeedCopyStage, writing: String?, copied: String,
                uncertain: String, noKey: String): String? = when (phase) {
        HardwareSeedCopyStage.SELECT, HardwareSeedCopyStage.CONFIRM -> null
        HardwareSeedCopyStage.WRITING -> writing
        HardwareSeedCopyStage.COPIED -> copied
        HardwareSeedCopyStage.FAILED -> uncertain
        HardwareSeedCopyStage.NO_KEY -> noKey
    }
}
