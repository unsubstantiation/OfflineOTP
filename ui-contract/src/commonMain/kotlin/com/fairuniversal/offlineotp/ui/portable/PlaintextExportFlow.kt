package com.fairuniversal.offlineotp.ui.portable

enum class PlaintextExportPhase { SELECT, CONFIRM, WRITING, SAVED, EXISTS, FAILED }
enum class PlaintextExportOutcome { SAVED, EXISTS, FAILED }

/** Common selection/consent/preparation/write-result lifecycle. Native hosts keep destinations,
 * workers and the actual write; common state never retains payloads, candidates or credentials.
 * Calls are confined to the host presentation executor.
 */
class PlaintextExportFlow(initial: PlaintextExportPhase) {
    init { require(initial == PlaintextExportPhase.SELECT || initial == PlaintextExportPhase.CONFIRM) }
    var phase = initial
        private set
    private var selection: Set<Int> = emptySet()
    val selectedIndices: Set<Int> get() = selection.toSet()
    private var generation: Long? = null
    private var closed = false
    private var preparing = false
    private var reserved = false

    fun bind(generation: Long): Boolean {
        if (closed || this.generation != null) return false
        this.generation = generation
        return true
    }

    private fun live(epoch: Long, permitted: Boolean) = !closed && generation == epoch && permitted

    fun current(epoch: Long, permitted: Boolean): Boolean = live(epoch, permitted)

    fun choose(indices: Set<Int>, candidateCount: Int, epoch: Long, permitted: Boolean): Boolean {
        if (!live(epoch, permitted) || phase != PlaintextExportPhase.SELECT || preparing || reserved) return false
        val selected = indices.filter { it in 0 until candidateCount }.toSet()
        if (selected.isEmpty()) return false
        selection = selected
        phase = PlaintextExportPhase.CONFIRM
        return true
    }

    /** Reserve the confirmation before any native serializer/capability callback can reenter it.
     * Rejected temporary bytes are wiped here; accepted bytes become the native write handoff's.
     */
    fun prepare(currentGeneration: () -> Long, permitted: () -> Boolean, create: () -> ByteArray): ByteArray? {
        if (closed || phase != PlaintextExportPhase.CONFIRM || preparing || reserved) return null
        preparing = true
        fun current(): Boolean = try {
            val allowed = permitted()
            live(currentGeneration(), allowed)
        } catch (_: Exception) { false }
        try {
            if (!current()) return null
            val bytes = try { create() } catch (_: Exception) {
                if (current()) phase = PlaintextExportPhase.FAILED
                return null
            }
            var accepted = false
            try {
                if (!current()) return null
                reserved = true
                accepted = true
                return bytes
            } finally { if (!accepted) bytes.fill(0) }
        } finally { preparing = false }
    }

    fun beginWrite(epoch: Long, permitted: Boolean): Boolean {
        if (!live(epoch, permitted) || phase != PlaintextExportPhase.CONFIRM || !reserved || preparing) return false
        reserved = false
        phase = PlaintextExportPhase.WRITING
        return true
    }

    fun complete(outcome: PlaintextExportOutcome, epoch: Long, permitted: Boolean): Boolean {
        if (!live(epoch, permitted) || phase != PlaintextExportPhase.WRITING) return false
        phase = when (outcome) {
            PlaintextExportOutcome.SAVED -> PlaintextExportPhase.SAVED
            PlaintextExportOutcome.EXISTS -> PlaintextExportPhase.EXISTS
            PlaintextExportOutcome.FAILED -> PlaintextExportPhase.FAILED
        }
        return true
    }

    fun close() { closed = true; reserved = false; selection = emptySet() }
}
