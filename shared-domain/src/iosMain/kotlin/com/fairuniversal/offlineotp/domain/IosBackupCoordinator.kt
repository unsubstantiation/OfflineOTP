@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.domain

import kotlinx.cinterop.*
import platform.Foundation.*

/** Runs synchronously on the host's backup worker, never the main-thread snapshot owner.
 * Keep the original provider URL: coordination may supply a different accessible URL to the accessor.
 */
internal enum class IosBackupCoordinationStage {
    NOT_STARTED, WAITING_FOR_ACCESSOR, VALIDATING_URL, ACCESSOR, COMPLETED,
    INVALID_URL, ACCESSOR_FAILED, DUPLICATE_ACCESSOR, FOUNDATION_ERROR, MISSING_ACCESSOR
}
internal enum class IosBackupCoordinationErrorDomain { COCOA, POSIX, OTHER }

internal class IosBackupDirectoryCoordinator(private val url: NSURL) : BackupDirectoryCoordinator {
    // Diagnostics are deliberately limited to fixed labels/counters; NSError descriptions/userInfo can contain paths.
    internal var stage = IosBackupCoordinationStage.NOT_STARTED
        private set
    internal var errorDomain: IosBackupCoordinationErrorDomain? = null
        private set
    internal var errorCode: Long? = null
        private set
    internal var accessorInvocations = 0
        private set

    // Inherit the common port's @Throws contract; do not redeclare a native override filter.
    override fun coordinate(accessor: (ManagedBackupDirectory) -> Unit): Boolean = memScoped {
        stage = IosBackupCoordinationStage.NOT_STARTED
        errorDomain = null; errorCode = null; accessorInvocations = 0
        require(url.scheme == "file")
        val error = alloc<ObjCObjectVar<NSError?>>(); error.value = null
        var accessorFailed = false
        stage = IosBackupCoordinationStage.WAITING_FOR_ACCESSOR
        NSFileCoordinator(filePresenter = null).coordinateWritingItemAtURL(url, options = NSFileCoordinatorWritingForMerging,
            error = error.ptr) { coordinated ->
            accessorInvocations++
            if (accessorInvocations != 1) {
                accessorFailed = true
                stage = IosBackupCoordinationStage.DUPLICATE_ACCESSOR
            } else {
                stage = IosBackupCoordinationStage.VALIDATING_URL
                try {
                    val coordinatedUrl = checkNotNull(coordinated)
                    require(coordinatedUrl.scheme == "file")
                    val path = checkNotNull(coordinatedUrl.path)
                    require(BackupLocationPolicy.validPath(path))
                    stage = IosBackupCoordinationStage.ACCESSOR
                    accessor(IosManagedBackupDirectory(path))
                    stage = IosBackupCoordinationStage.COMPLETED
                } catch (_: Exception) {
                    accessorFailed = true
                    stage = if (stage == IosBackupCoordinationStage.VALIDATING_URL)
                        IosBackupCoordinationStage.INVALID_URL else IosBackupCoordinationStage.ACCESSOR_FAILED
                }
            }
        }
        error.value?.let { failure ->
            errorDomain = when (failure.domain) {
                NSCocoaErrorDomain -> IosBackupCoordinationErrorDomain.COCOA
                NSPOSIXErrorDomain -> IosBackupCoordinationErrorDomain.POSIX
                else -> IosBackupCoordinationErrorDomain.OTHER
            }
            errorCode = failure.code
            stage = IosBackupCoordinationStage.FOUNDATION_ERROR
        }
        if (error.value == null && accessorInvocations == 0) stage = IosBackupCoordinationStage.MISSING_ACCESSOR
        error.value == null && !accessorFailed && accessorInvocations == 1
    }
    override fun toString() = "IosBackupDirectoryCoordinator(redacted)"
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
