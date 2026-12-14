package com.fairuniversal.offlineotp.ui.portable

/** UI-executor-confined local-record removal. Native adapters retain storage atomicity and worker
 * cancellation. Confirmation admits one removal; neither failure nor cancellation retries it.
 */
class HardwareRemovalFlow(private val generation: Long) {
    var phase: PortableHardwareRemovalPhase = PortableHardwareRemovalPhase.CONFIRM
        private set
    private var closed = false
    private var checking = false

    /** Primitive bridge for synchronous native effects; mutation authority is still rechecked natively. */
    fun beginSnapshot(currentGeneration: Long, permitted: Boolean): Boolean = begin({ currentGeneration }, { permitted })

    fun begin(currentGeneration: () -> Long, permitted: () -> Boolean): Boolean {
        if (closed || checking || phase != PortableHardwareRemovalPhase.CONFIRM) return false
        checking = true
        try {
            val admitted = try { permitted() && currentGeneration() == generation && !closed }
                catch (_: Exception) { false }
            if (!admitted) return false
            phase = PortableHardwareRemovalPhase.REMOVING
            return true
        } finally { checking = false }
    }

    fun complete(success: Boolean, currentGeneration: Long, permitted: Boolean): Boolean {
        if (closed || phase != PortableHardwareRemovalPhase.REMOVING) return false
        if (!permitted || currentGeneration != generation) { close(); return false }
        phase = if (success) PortableHardwareRemovalPhase.REMOVED else PortableHardwareRemovalPhase.FAILED
        return true
    }

    fun message(words: VaultHardwareStrings = VaultHardwareStrings()): String = message(words.removeDone, words.removeRecordFailed)

    fun message(done: String, failed: String): String = when (phase) {
        PortableHardwareRemovalPhase.REMOVED -> done
        PortableHardwareRemovalPhase.FAILED -> failed
        else -> ""
    }

    fun close() { closed = true }
}
