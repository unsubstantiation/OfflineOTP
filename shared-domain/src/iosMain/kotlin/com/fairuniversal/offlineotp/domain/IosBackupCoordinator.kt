@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.domain

import kotlinx.cinterop.*
import platform.Foundation.*

/** Runs synchronously on the host's backup worker, never the main-thread snapshot owner.
 * Keep the original provider URL: coordination may supply a different accessible URL to the accessor.
 */
internal class IosBackupDirectoryCoordinator(private val url: NSURL) : BackupDirectoryCoordinator {
    // Inherit the common port's @Throws contract; do not redeclare a native override filter.
    override fun coordinate(accessor: (ManagedBackupDirectory) -> Unit): Boolean = memScoped {
        require(url.scheme == "file")
        val error = alloc<ObjCObjectVar<NSError?>>(); error.value = null
        var accessorFailed = false
        NSFileCoordinator(filePresenter = null).coordinateWritingItemAtURL(url, options = NSFileCoordinatorWritingForMerging,
            error = error.ptr) { coordinated ->
            try {
                val coordinatedUrl = checkNotNull(coordinated)
                require(coordinatedUrl.scheme == "file")
                val path = checkNotNull(coordinatedUrl.path)
                require(BackupLocationPolicy.validPath(path))
                accessor(IosManagedBackupDirectory(path))
            } catch (_: Exception) { accessorFailed = true }
        }
        error.value == null && !accessorFailed
    }
}

class IosCoordinatedAutomaticBackup {
    fun write(directory: NSURL, admission: BackupWorkAdmission, encrypted: ByteArray, keep: Int, fileExtension: String): Boolean {
        val milliseconds = (NSDate().timeIntervalSince1970 * 1000).toLong()
        val name = AutomaticBackupExecutor().name(milliseconds, NSUUID().UUIDString.lowercase(), fileExtension) ?: return false
        return CoordinatedAutomaticBackup().write(IosBackupDirectoryCoordinator(directory), admission, name, encrypted, keep, fileExtension)
    }
    fun prune(directory: NSURL, admission: BackupWorkAdmission, keep: Int, fileExtension: String): Boolean =
        CoordinatedAutomaticBackup().prune(IosBackupDirectoryCoordinator(directory), admission, keep, fileExtension)
    override fun toString() = "IosCoordinatedAutomaticBackup(redacted)"
}
