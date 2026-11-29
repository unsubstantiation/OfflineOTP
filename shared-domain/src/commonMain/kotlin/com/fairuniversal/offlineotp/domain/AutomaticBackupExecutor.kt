package com.fairuniversal.offlineotp.domain

/** Capability scoped to one managed directory. Names are basenames, never paths. Implementations
 * must reject symlinks/nonregular files, bound reads, create exclusively with private permissions,
 * and recheck file kind before removal. Caller holds provider coordination for the whole operation.
 */
interface ManagedBackupDirectory {
    @Throws(Exception::class) fun regularNames(): List<String>
    @Throws(Exception::class) fun writeNew(name: String, bytes: ByteArray)
    @Throws(Exception::class) fun read(name: String): ByteArray
    @Throws(Exception::class) fun removeRegular(name: String)
}
/** Thread-safe revocation belongs to the platform adapter; check immediately before each effect. */
interface BackupWorkAdmission { fun active(): Boolean }
enum class BackupExecutionFailure { INVALID_INPUT, CANCELLED, WRITE_FAILED, VERIFICATION_FAILED, RETENTION_FAILED }
class BackupExecutionResult internal constructor(val failure: BackupExecutionFailure?) {
    val saved: Boolean get() = failure == null
    override fun toString() = "BackupExecutionResult(redacted)"
}

/** Consumes borrowed encrypted bytes only; never deletes a failed/partial output on uncertain I/O.
 * Successful exclusive creation plus exact readback is required before retention can start.
 * Cancellation may leave a completed/partial ciphertext file but never authorizes later pruning.
 */
class AutomaticBackupExecutor {
    fun name(milliseconds: Long, nonce: String, fileExtension: String): String? {
        if (milliseconds !in 0..9_999_999_999_999_999L) return null
        val name = "auto-${milliseconds.toString().padStart(16, '0')}-$nonce.$fileExtension"
        return name.takeIf { AutomaticBackupRetention().managedName(it, fileExtension) }
    }
    fun write(directory: ManagedBackupDirectory, admission: BackupWorkAdmission, name: String,
        encrypted: ByteArray, keep: Int, fileExtension: String): BackupExecutionResult {
        if (!valid(keep, fileExtension) || !AutomaticBackupRetention().managedName(name, fileExtension) ||
            encrypted.size !in 1..VaultPersistenceExecutor.MAX_BYTES) return failure(BackupExecutionFailure.INVALID_INPUT)
        if (!admission.active()) return failure(BackupExecutionFailure.CANCELLED)
        try { directory.writeNew(name, encrypted) }
        catch (_: Exception) { return failure(BackupExecutionFailure.WRITE_FAILED) }
        if (!admission.active()) return failure(BackupExecutionFailure.CANCELLED)
        try {
            val readback = directory.read(name)
            try { if (!readback.contentEquals(encrypted)) return failure(BackupExecutionFailure.VERIFICATION_FAILED) }
            finally { readback.fill(0) }
        } catch (_: Exception) { return failure(BackupExecutionFailure.VERIFICATION_FAILED) }
        return pruneInternal(directory, admission, keep, fileExtension, name)
    }
    fun prune(directory: ManagedBackupDirectory, admission: BackupWorkAdmission, keep: Int, fileExtension: String): BackupExecutionResult =
        if (!valid(keep, fileExtension)) failure(BackupExecutionFailure.INVALID_INPUT)
        else pruneInternal(directory, admission, keep, fileExtension, null)

    private fun pruneInternal(directory: ManagedBackupDirectory, admission: BackupWorkAdmission, keep: Int,
        fileExtension: String, protectedName: String?): BackupExecutionResult {
        if (!admission.active()) return failure(BackupExecutionFailure.CANCELLED)
        try {
            val names = directory.regularNames()
            // Fail closed on an unbounded provider response; never turn a bad listing into deletions.
            if (names.size > 100_000 || names.any { it.length > 4096 }) return failure(BackupExecutionFailure.RETENTION_FAILED)
            val plan = AutomaticBackupRetention().managedPlan(names, keep, fileExtension)
            for (name in plan) {
                if (!admission.active()) return failure(BackupExecutionFailure.CANCELLED)
                // Clock rollback must not cause the backup just verified to be removed.
                if (name != protectedName) directory.removeRegular(name)
            }
        } catch (_: Exception) { return failure(BackupExecutionFailure.RETENTION_FAILED) }
        return if (admission.active()) BackupExecutionResult(null) else failure(BackupExecutionFailure.CANCELLED)
    }
    private fun valid(keep: Int, fileExtension: String) = keep in 1..100 && fileExtension in listOf("aes", "offlineotp")
    private fun failure(error: BackupExecutionFailure) = BackupExecutionResult(error)
    override fun toString() = "AutomaticBackupExecutor(redacted)"
}
