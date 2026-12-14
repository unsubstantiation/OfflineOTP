package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.RestoreFailure
import com.fairuniversal.offlineotp.domain.RestoreWorkflow

class FirstRunRestoreDecoded(val count: Int, val unique: Boolean)
interface FirstRunRestoreExecutionPort {
    fun generation(): Long
    fun permitted(): Boolean
    fun destinationEmpty(): Boolean
    /** Native adapters retain decoded objects and return only validation facts. */
    fun decode(): FirstRunRestoreDecoded?
    /** Must recheck destination identity and authority under the native storage mutation boundary. */
    fun install(): Boolean
    fun releaseDecoded()
}
class FirstRunRestoreExecutionResult(val installed: Boolean, val installStarted: Boolean, val failure: RestoreFailure?)

/** The setup Restore action is explicit consent for this backup/new destination. This synchronous
 * executor runs wherever the native task belongs; it never schedules work or owns native payloads.
 * Decode, validate, consent, install ordering lives here rather than separately in each platform.
 */
class FirstRunRestoreExecution {
    private var executing = false
    private var consumed = false

    fun execute(port: FirstRunRestoreExecutionPort): FirstRunRestoreExecutionResult {
        if (executing || consumed) return FirstRunRestoreExecutionResult(false, false, RestoreFailure.STALE)
        executing = true
        consumed = true
        val workflow = RestoreWorkflow()
        var installStarted = false
        try {
            val generation = port.generation()
            val ticket = workflow.start(generation, true)
            fun current(): Boolean = port.permitted() && port.destinationEmpty() && port.generation() == generation
            if (!current()) return FirstRunRestoreExecutionResult(false, false, RestoreFailure.STALE)
            val decoded = port.decode() ?: return FirstRunRestoreExecutionResult(false, false, RestoreFailure.READ)
            if (!workflow.decoded(ticket, port.generation(), current(), decoded.count, decoded.unique) ||
                !workflow.confirm(ticket, port.generation(), current(), true) ||
                !workflow.beginInstall(ticket, port.generation(), current(), decoded.count)) {
                return FirstRunRestoreExecutionResult(false, false, workflow.failure ?: RestoreFailure.STALE)
            }
            installStarted = true
            val installed = port.install()
            workflow.installed(ticket, installed)
            return FirstRunRestoreExecutionResult(installed, true, if (installed) null else RestoreFailure.STORAGE)
        } catch (_: Exception) {
            return FirstRunRestoreExecutionResult(false, installStarted, if (installStarted) RestoreFailure.STORAGE else RestoreFailure.READ)
        } finally {
            workflow.cancel()
            try { port.releaseDecoded() } finally { executing = false }
        }
    }
}
