package com.fairuniversal.offlineotp.ui.portable

/** Generic file-import presentation lifetime. Does not retain files, passwords or entries.
 * Native executors serialize presentation calls and release every rejected decoded payload.
 * Unlike a full restore, an empty generic import is a valid decoded result (the installer may
 * report zero changes). Native storage still validates the final merged vault under its lock.
 */
class FileImportPreviewFlow(private val generation: Long) {
    private enum class Phase { READY, READING, PREVIEW, INSTALLING, FAILED, DONE, CLOSED }
    private var phase = Phase.READY
    private var checking = false
    private var serial = 0L
    private var decodedCount: Int? = null
    private var installFailed = false
    val busy: Boolean get() = phase == Phase.READING || phase == Phase.INSTALLING
    val failed: Boolean get() = installFailed || phase == Phase.FAILED
    val revoked: Boolean get() = phase == Phase.CLOSED
    val count: Int? get() = if (phase == Phase.PREVIEW) decodedCount else null

    private fun live(port: RestorePreviewAuthority): Boolean = try {
        port.authorized() && port.generation() == generation && phase != Phase.CLOSED
    } catch (_: Exception) { false }

    fun beginRead(port: RestorePreviewAuthority): Long {
        if (checking || phase !in setOf(Phase.READY, Phase.FAILED) || serial == Long.MAX_VALUE) return 0L
        checking = true
        try {
            if (!live(port)) { close(); return 0L }
            serial++; decodedCount = null; installFailed = false; phase = Phase.READING
            return serial
        } finally { checking = false }
    }

    /** Null denotes a native read/decode error, not an empty decoded document. */
    fun decoded(ticket: Long, port: RestorePreviewAuthority, count: Int?): Boolean {
        if (checking || ticket != serial || phase != Phase.READING) return false
        checking = true
        try {
            if (!live(port)) { close(); return false }
            if (count == null || count < 0) { phase = Phase.FAILED; return false }
            decodedCount = count; phase = Phase.PREVIEW
            return true
        } finally { checking = false }
    }

    /** Selected indices are copied/validated before native entries are transferred to storage.
     * Null means all decoded entries; an explicitly empty selection is not confirmation. */
    fun beginInstall(port: RestorePreviewAuthority, selected: Set<Int>?): List<Int>? {
        if (checking || phase != Phase.PREVIEW) return null
        checking = true
        try {
            if (!live(port)) { close(); return null }
            val size = decodedCount ?: return null
            val indices = ImportSelectionPolicy.indices(selected?.toList(), size) ?: return null
            installFailed = false
            phase = Phase.INSTALLING
            return indices
        } finally { checking = false }
    }

    /** Retrying without decoding is allowed only when the native adapter kept its original
     * decoded snapshot and transferred detached copies to storage. Consumed input must be reread. */
    fun complete(port: RestorePreviewAuthority, success: Boolean, previewRetained: Boolean = false): Boolean {
        if (checking || phase != Phase.INSTALLING) return false
        checking = true
        try {
            if (!live(port)) { close(); return false }
            installFailed = !success
            if (success || !previewRetained) decodedCount = null
            phase = if (success) Phase.DONE else if (previewRetained) Phase.PREVIEW else Phase.FAILED
            return true
        } finally { checking = false }
    }

    fun close() { decodedCount = null; installFailed = false; phase = Phase.CLOSED }
}
