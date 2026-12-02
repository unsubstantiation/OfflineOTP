package com.fairuniversal.offlineotp.domain

/** Explicit destructive reset only; caller locks the session before entry and serializes the
 * entire call. exists must include all atomic staging/rollback sidecars, not just live files. */
enum class VaultResetFile { VAULT, BACKUP, JOURNAL }
interface VaultResetPort {
    fun invalidateHardware()
    fun invalidateBiometric()
    fun delete(file: VaultResetFile)
    fun exists(file: VaultResetFile): Boolean
    /** Must report unsuccessful durable acknowledgment as an exception. */
    fun clearPendingBackup()
}

/** Never clears the old admission, even on success: its in-flight users stay revoked.
 * The caller may construct fresh owners only after this verified destructive reset succeeds. */
class VaultResetExecutor(private val admission: VaultMutationAdmission) {
    private var active = false
    fun reset(port: VaultResetPort): Boolean {
        if (active) return false
        active = true
        admission.quarantine()
        return try {
            port.invalidateHardware()
            port.invalidateBiometric()
            for (file in VaultResetFile.entries) {
                port.delete(file)
                if (port.exists(file)) return false
            }
            port.clearPendingBackup()
            // Recheck after callbacks: a stale/reentrant writer must not resurrect a file.
            VaultResetFile.entries.none { port.exists(it) }
        } catch (_: Exception) { false }
        finally { active = false }
    }
}
