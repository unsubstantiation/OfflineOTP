package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Utilities.JvmOperationLock
import com.fairuniversal.offlineotp.domain.WriteLeaseGate

/** JVM synchronization adapter; lease/adoption/recovery decisions belong to common code. */
class DesktopWriteGate {
    private val gate = WriteLeaseGate(JvmOperationLock())
    val busy: Boolean get() = gate.busy
    val recoveryRequired: Boolean get() = gate.recoveryRequired
    fun acquire(): WriteLeaseGate.Lease? = gate.acquire()
    fun <T> exclusive(rejected: T, operation: () -> T): T = gate.exclusive(rejected, operation)
    fun recoverAfterLock(sessionLocked: Boolean): Boolean = gate.recoverAfterLock(sessionLocked)
}
