package com.fairuniversal.offlineotp.ui.portable

enum class EncryptedBackupExportPhase { READY, PREPARING, WRITING, SAVED, FAILED, CLOSED }
enum class EncryptedBackupExportFailure { PASSWORD, EXPORT, EXISTS }
interface BackupExportAuthority {
    fun generation(): Long
    fun authorized(): Boolean
}

/** Presentation-thread lifecycle only; no keys, passwords, payloads, files or workers.
 * Reserve BEFORE native snapshot callbacks. Native storage still checks currency at the write
 * boundary; cancelling after that boundary cannot undo a write. SAVED means the supplied native
 * effect succeeded (generation on share-sheet hosts), not that a share recipient saved the file.
 */
class EncryptedBackupExportFlow(private val generation: Long) {
    var phase = EncryptedBackupExportPhase.READY
        private set
    var failure: EncryptedBackupExportFailure? = null
        private set
    private var checking = false
    val busy: Boolean get() = phase == EncryptedBackupExportPhase.PREPARING || phase == EncryptedBackupExportPhase.WRITING
    val succeeded: Boolean get() = phase == EncryptedBackupExportPhase.SAVED
    private fun live(port: BackupExportAuthority): Boolean = try {
        port.authorized() && port.generation() == generation && phase != EncryptedBackupExportPhase.CLOSED
    } catch (_: Exception) { false }

    fun begin(port: BackupExportAuthority): Boolean {
        if (checking || phase !in setOf(EncryptedBackupExportPhase.READY, EncryptedBackupExportPhase.FAILED)) return false
        checking = true
        try {
            if (!live(port)) { close(); return false }
            failure = null
            phase = EncryptedBackupExportPhase.PREPARING
            return true
        } finally { checking = false }
    }

    fun preparationFailed(port: BackupExportAuthority, reason: EncryptedBackupExportFailure): Boolean {
        if (checking || phase != EncryptedBackupExportPhase.PREPARING) return false
        checking = true
        try {
            if (!live(port)) { close(); return false }
            failure = reason
            phase = EncryptedBackupExportPhase.FAILED
            return true
        } finally { checking = false }
    }

    fun prepared(port: BackupExportAuthority): Boolean {
        if (checking || phase != EncryptedBackupExportPhase.PREPARING) return false
        checking = true
        try {
            if (!live(port)) { close(); return false }
            phase = EncryptedBackupExportPhase.WRITING
            return true
        } finally { checking = false }
    }

    fun complete(port: BackupExportAuthority, reason: EncryptedBackupExportFailure?): Boolean {
        if (checking || phase != EncryptedBackupExportPhase.WRITING) return false
        checking = true
        try {
            if (!live(port)) { close(); return false }
            failure = reason
            phase = if (reason == null) EncryptedBackupExportPhase.SAVED else EncryptedBackupExportPhase.FAILED
            return true
        } finally { checking = false }
    }

    fun close() { phase = EncryptedBackupExportPhase.CLOSED; failure = null }
}
