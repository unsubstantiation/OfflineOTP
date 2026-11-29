package com.fairuniversal.offlineotp.domain

/** Synchronous provider coordination contract: invoke accessor at most once, before returning.
 * A false return means coordination failed, even if the accessor already performed a write.
 */
interface BackupDirectoryCoordinator {
    @Throws(Exception::class)
    fun coordinate(accessor: (ManagedBackupDirectory) -> Unit): Boolean
}

/** Never treats a missing/duplicate accessor or an error after accessor execution as success.
 * An uncertain provider acknowledgment never triggers cleanup/retry/rollback here.
 */
class CoordinatedAutomaticBackup {
    fun write(coordinator: BackupDirectoryCoordinator, admission: BackupWorkAdmission, name: String,
        encrypted: ByteArray, keep: Int, fileExtension: String): Boolean = execute(coordinator, admission) {
        AutomaticBackupExecutor().write(it, admission, name, encrypted, keep, fileExtension).saved
    }
    fun prune(coordinator: BackupDirectoryCoordinator, admission: BackupWorkAdmission, keep: Int,
        fileExtension: String): Boolean = execute(coordinator, admission) {
        AutomaticBackupExecutor().prune(it, admission, keep, fileExtension).saved
    }
    private fun execute(coordinator: BackupDirectoryCoordinator, admission: BackupWorkAdmission,
        operation: (ManagedBackupDirectory) -> Boolean): Boolean {
        if (!admission.active()) return false
        var invocations = 0
        var completed = false
        var accepting = true
        val coordinated = try {
            coordinator.coordinate { directory ->
                if (accepting) {
                    invocations++
                    if (invocations == 1 && admission.active()) completed = operation(directory)
                }
            }
        } catch (_: Exception) { false }
        finally { accepting = false }
        return coordinated && invocations == 1 && completed && admission.active()
    }
    override fun toString() = "CoordinatedAutomaticBackup(redacted)"
}
