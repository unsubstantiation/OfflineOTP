package com.fairuniversal.offlineotp.ui.portable

enum class WriteRecoveryDecision { READY, WAIT, RELOAD_REQUIRED }
interface WriteRecoveryPort {
    fun busy(): Boolean
    fun recoveryRequired(): Boolean
    fun lockSession()
    fun sessionLocked(): Boolean
    fun recoverAfterLock(): Boolean
}

/** A lost result may represent a successful write. Never retry it or release authority while a
 * stale session can overwrite it. Native ports supply storage facts and lock/window effects only.
 */
class WriteRecoveryFlow {
    private var checking = false
    fun check(port: WriteRecoveryPort): WriteRecoveryDecision {
        if (checking) return WriteRecoveryDecision.WAIT
        checking = true
        try {
            if (!port.busy()) return WriteRecoveryDecision.READY
            if (!port.recoveryRequired()) return WriteRecoveryDecision.WAIT
            port.lockSession()
            if (!port.sessionLocked() || !port.recoveryRequired()) return WriteRecoveryDecision.WAIT
            return if (port.recoverAfterLock()) WriteRecoveryDecision.RELOAD_REQUIRED else WriteRecoveryDecision.WAIT
        } catch (_: Exception) {
            return WriteRecoveryDecision.WAIT
        } finally { checking = false }
    }
}
