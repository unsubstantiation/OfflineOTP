package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.RestorePhase
import com.fairuniversal.offlineotp.domain.RestoreWorkflow

interface RestorePreviewAuthority {
    fun generation(): Long
    fun authorized(): Boolean
}

/** Presentation-executor-confined preview/read/confirm lifetime. Native adapters own decoded
 * entries and workers, and must release every rejected result. This owner never retains passwords,
 * file contents or model objects. Native installation still rechecks identity under its storage lock.
 */
class RestorePreviewFlow(private val generation: Long) {
    private val workflow = RestoreWorkflow()
    private var ticket = 0L
    private var closed = false
    private var checking = false
    private var inputFailed = false
    val busy: Boolean get() = workflow.phase == RestorePhase.READING || workflow.phase == RestorePhase.INSTALLING
    val failed: Boolean get() = inputFailed || workflow.phase == RestorePhase.FAILED
    val count: Int? get() = if (workflow.phase in setOf(RestorePhase.PREVIEW, RestorePhase.CONFIRMED, RestorePhase.INSTALLING)) workflow.count else null
    val replace: Boolean get() = workflow.replace

    private fun live(port: RestorePreviewAuthority): Boolean = try {
        val allowed = port.authorized()
        allowed && port.generation() == generation && !closed
    } catch (_: Exception) { false }

    fun beginRead(port: RestorePreviewAuthority, password: String, format: String?): Long {
        if (closed || checking || busy || count != null || workflow.phase == RestorePhase.SUCCEEDED) return 0L
        checking = true
        try {
            if (!live(port)) return 0L
            if (password.isEmpty() || password.length > PortableInputBounds.MAX_TEXT_CHARS ||
                (format != null && format !in setOf("auto", "vault-copy", "andotp"))) {
                inputFailed = true
                return 0L
            }
            inputFailed = false
            ticket = workflow.start(generation, false)
            return ticket
        } finally { checking = false }
    }

    /** A retained native decrypt task already validated credentials; no placeholder password. */
    fun beginDocumentRead(port: RestorePreviewAuthority): Long {
        if (closed || checking || busy || count != null || workflow.phase == RestorePhase.SUCCEEDED) return 0L
        checking = true
        try {
            if (!live(port)) return 0L
            inputFailed = false
            ticket = workflow.start(generation, false)
            return ticket
        } finally { checking = false }
    }

    fun decoded(readTicket: Long, port: RestorePreviewAuthority, count: Int, unique: Boolean): Boolean =
        finishRead(readTicket, port, count, unique)

    fun readFailed(readTicket: Long, port: RestorePreviewAuthority): Boolean = finishRead(readTicket, port, null, false)

    private fun finishRead(readTicket: Long, port: RestorePreviewAuthority, count: Int?, unique: Boolean): Boolean {
        if (closed || checking || readTicket != ticket) return false
        checking = true
        try {
            val permitted = live(port)
            return if (count == null) {
                workflow.readFailed(readTicket, generation, permitted)
                false
            } else workflow.decoded(readTicket, generation, permitted, count, unique)
        } finally { checking = false }
    }

    fun beginInstall(port: RestorePreviewAuthority, replace: Boolean, resultCount: Int): Boolean {
        if (closed || checking || workflow.phase != RestorePhase.PREVIEW) return false
        checking = true
        try {
            if (!workflow.confirm(ticket, generation, live(port), replace)) return false
            return workflow.beginInstall(ticket, generation, live(port), resultCount)
        } finally { checking = false }
    }

    fun complete(port: RestorePreviewAuthority, success: Boolean): Boolean {
        if (closed || checking || workflow.phase != RestorePhase.INSTALLING) return false
        checking = true
        try {
            if (!live(port)) { close(); return false }
            workflow.installed(ticket, success)
            return true
        } finally { checking = false }
    }

    fun close() { closed = true; workflow.cancel() }
}
