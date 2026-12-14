package com.fairuniversal.offlineotp.ui.portable

/** Owned transient bytes; never a saved draft or diagnostic value. */
class PreferencesExportPayload(val bytes: ByteArray, val keysWritten: Int, val includesSecrets: Boolean) {
    fun clear() { bytes.fill(0) }
    override fun toString() = "PreferencesExportPayload(redacted)"
}
interface PreferencesExportPort {
    fun generation(): Long
    fun authorized(): Boolean
    fun prepare(includeSecrets: Boolean): PreferencesExportPayload
    fun write(destination: String, payload: PreferencesExportPayload, authorized: () -> Boolean): Boolean
}
enum class PreferencesExportFeedback { FAILED, SAVED, SAVED_WITH_SECRETS }
class PreferencesExportCompletion(val feedback: PreferencesExportFeedback, val keysWritten: Int = 0)

/** Common pending-picker payload lifetime, one-shot save, zeroization and result presentation. */
class PreferencesExportFlow(private val port: PreferencesExportPort) {
    private var payload: PreferencesExportPayload? = null
    private var generation = -1L
    private var busy = false
    private var revision = 0L
    var completion: PreferencesExportCompletion? = null
        private set
    private fun live(epoch: Long, serial: Long): Boolean = try {
        val authorized = port.authorized()
        val currentGeneration = port.generation()
        authorized && revision == serial && currentGeneration == epoch
    } catch (_: Exception) { false }

    fun prepare(includeSecrets: Boolean): Boolean {
        if (busy) return false
        busy = true
        try {
            clear()
            val serial = revision
            val epoch = try { port.generation() } catch (_: Exception) { return false }
            if (!live(epoch, serial)) return false
            val prepared = try { port.prepare(includeSecrets) } catch (_: Exception) {
                if (live(epoch, serial)) completion = PreferencesExportCompletion(PreferencesExportFeedback.FAILED)
                return false
            }
            var retained = false
            try {
                if (!live(epoch, serial)) return false
                payload = prepared; generation = epoch
                retained = true
                return true
            } finally { if (!retained) prepared.clear() }
        } finally { busy = false }
    }
    fun save(destination: String): PreferencesExportCompletion? {
        if (busy) return null
        val pending = payload ?: return null
        payload = null
        val epoch = generation; generation = -1
        val serial = revision
        busy = true
        try {
            if (!live(epoch, serial)) return null
            val saved = try { port.write(destination, pending) { live(epoch, serial) } } catch (_: Exception) { false }
            if (!live(epoch, serial)) return null
            return PreferencesExportCompletion(when {
                !saved -> PreferencesExportFeedback.FAILED
                pending.includesSecrets -> PreferencesExportFeedback.SAVED_WITH_SECRETS
                else -> PreferencesExportFeedback.SAVED
            }, pending.keysWritten).also { completion = it }
        } finally { pending.clear(); busy = false }
    }
    /** Cancellation/lock/disposal revokes callbacks and clears pending bytes, but permits later exports. */
    fun clear() { revision++; payload?.clear(); payload = null; generation = -1; completion = null }
}
