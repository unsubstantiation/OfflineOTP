package com.fairuniversal.offlineotp.ui.portable

enum class PlaintextExportKind { ARCHIVE, PASSWORDS, EMAIL, THUNDERBIRD }

interface PlaintextExportHandoffPort {
    fun generation(): Long
    fun revision(): Long
    fun authorized(): Boolean
    /** Native payload retained by this port until accepted handoff or release. */
    fun prepare(): Boolean
    /** Starts a native share/save capability. Acceptance is NOT proof a file was saved. */
    fun handoff(): Boolean
    fun release()
}
class PlaintextExportHandoffResult(val accepted: Boolean, val closeSurface: Boolean, val handedOff: Boolean)

/** One explicit plaintext disclosure tied to the selected snapshot. No bytes or native model objects
 * are retained here. Native share handoff never masquerades as a confirmed filesystem save.
 */
class PlaintextExportConsent(val kind: PlaintextExportKind, generation: Long, private val revision: Long,
                             val count: Int = 0, val selectedPosition: Int = 1, val allAccounts: Boolean = false) {
    private val flow = PlaintextExportFlow(PlaintextExportPhase.CONFIRM).also { check(it.bind(generation)) }
    val phase: PlaintextExportPhase get() = flow.phase
    private var executing = false
    private var closed = false

    fun execute(port: PlaintextExportHandoffPort): PlaintextExportHandoffResult {
        if (closed || executing) return PlaintextExportHandoffResult(false, false, false)
        if (phase != PlaintextExportPhase.CONFIRM) {
            close()
            return PlaintextExportHandoffResult(true, true, false)
        }
        executing = true
        fun permitted(): Boolean = !closed && port.authorized() && port.revision() == revision && !closed
        try {
            val marker = flow.prepare(port::generation, ::permitted) {
                check(port.prepare())
                byteArrayOf() // Only a reservation token; actual native data never crosses this boundary.
            } ?: run {
                if (phase == PlaintextExportPhase.FAILED) return PlaintextExportHandoffResult(true, false, false)
                close()
                return PlaintextExportHandoffResult(false, true, false)
            }
            marker.fill(0)
            val ready = permitted()
            if (!flow.beginWrite(port.generation(), ready)) {
                close()
                return PlaintextExportHandoffResult(false, true, false)
            }
            val handedOff = try { port.handoff() } catch (_: Exception) { false }
            if (!handedOff) {
                flow.complete(PlaintextExportOutcome.FAILED, port.generation(), permitted())
                return PlaintextExportHandoffResult(true, false, false)
            }
            close()
            return PlaintextExportHandoffResult(true, true, true)
        } catch (_: Exception) {
            close()
            return PlaintextExportHandoffResult(false, true, false)
        } finally {
            try { port.release() } finally { executing = false }
        }
    }

    fun close() { closed = true; flow.close() }
}
