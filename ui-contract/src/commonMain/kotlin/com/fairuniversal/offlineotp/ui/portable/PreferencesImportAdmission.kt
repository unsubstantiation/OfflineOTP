package com.fairuniversal.offlineotp.ui.portable

interface PreferencesImportAuthority {
    fun generation(): Long
    fun authorized(): Boolean
}

/** Shared sync/async settings-preview and apply lifetime. Native adapters retain bytes/plans;
 * common state owns retry, single-use in-flight admission, and session-bound completion. */
class PreferencesImportAdmission(private val generation: Long) {
    private enum class Phase { READY, READING, PREVIEW, APPLYING, DONE, CLOSED }
    private var phase = Phase.READY
    private var checking = false
    private var serial = 0L
    var preview: PreferencesImportSummary? = null
        private set
    var failure: PreferencesImportFailure? = null
        private set
    val busy: Boolean get() = phase == Phase.READING || phase == Phase.APPLYING
    val revoked: Boolean get() = phase == Phase.CLOSED
    private fun live(port: PreferencesImportAuthority): Boolean = try {
        port.authorized() && port.generation() == generation && generation >= 0 && phase != Phase.CLOSED
    } catch (_: Exception) { false }

    fun beginRead(port: PreferencesImportAuthority): Long {
        if (checking || phase != Phase.READY || serial == Long.MAX_VALUE) return 0L
        checking = true
        try {
            if (!live(port)) { close(); return 0L }
            serial++; phase = Phase.READING; failure = null
            return serial
        } finally { checking = false }
    }

    fun decoded(ticket: Long, port: PreferencesImportAuthority, summary: PreferencesImportSummary?,
                error: PreferencesImportFailure): Boolean {
        if (checking || phase != Phase.READING || ticket != serial) return false
        checking = true
        try {
            if (!live(port)) { close(); return false }
            if (summary == null || summary.applied < 0 || summary.skipped < 0) { failure = error; close(); return false }
            preview = summary; phase = Phase.PREVIEW
            return true
        } finally { checking = false }
    }

    fun beginApply(port: PreferencesImportAuthority): Boolean {
        if (checking || phase != Phase.PREVIEW) return false
        checking = true
        try {
            if (!live(port)) { close(); return false }
            failure = null; phase = Phase.APPLYING
            return true
        } finally { checking = false }
    }

    fun complete(port: PreferencesImportAuthority, success: Boolean, error: PreferencesImportFailure): Boolean {
        if (checking || phase != Phase.APPLYING) return false
        checking = true
        try {
            if (!live(port)) { close(); return false }
            if (success) { phase = Phase.DONE; preview = null }
            else { phase = Phase.PREVIEW; failure = error }
            return true
        } finally { checking = false }
    }

    fun close() { phase = Phase.CLOSED; preview = null }
}
