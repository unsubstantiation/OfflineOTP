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

/** The one Foundation call in this file, behind a seam.
 *
 * `NSFileCoordinator` reaches the platform's coordination service over XPC, and that service answers a
 * process it can attribute to a container. A bare `simctl spawn`-launched test executable is not one: it
 * can create and write files itself (POSIX), while every `coordinateWritingItemAtURL` comes back Cocoa
 * 512 with the accessor never invoked — the diagnosis `AppleBackupCoordinatorTest` prints. So this
 * file's state machine is tested by scripting the coordinator, and the real Foundation path is proven
 * by the app-hosted XCTest (`ios/App/Tests/SharedCoordinatedBackupTests.swift`), which runs inside a
 * container where coordination is served. Production never substitutes anything else here.
 */
internal fun interface FileCoordination {
    /** Runs [accessor] under Foundation's coordination; returns its error, or null if it coordinated. */
    fun coordinate(url: NSURL, accessor: (NSURL?) -> Unit): NSError?
}

internal class FoundationFileCoordination : FileCoordination {
    override fun coordinate(url: NSURL, accessor: (NSURL?) -> Unit): NSError? = memScoped {
        val error = alloc<ObjCObjectVar<NSError?>>()
        error.value = null
        NSFileCoordinator(filePresenter = null).coordinateWritingItemAtURL(url, options = 0uL,
            error = error.ptr) { coordinated -> accessor(coordinated) }
        error.value
    }
}

internal class IosBackupDirectoryCoordinator(
    private val url: NSURL,
    private val coordination: FileCoordination = FoundationFileCoordination()
) : BackupDirectoryCoordinator {
    // Diagnostics are deliberately limited to fixed labels/counters; NSError descriptions/userInfo can contain paths.
    internal var stage = IosBackupCoordinationStage.NOT_STARTED
        private set
    internal var errorDomain: IosBackupCoordinationErrorDomain? = null
        private set
    internal var errorCode: Long? = null
        private set
    internal var underlyingErrorDomain: IosBackupCoordinationErrorDomain? = null
        private set
    internal var underlyingErrorCode: Long? = null
        private set
    internal var accessorInvocations = 0
        private set

    // Inherit the common port's @Throws contract; do not redeclare a native override filter.
    override fun coordinate(accessor: (ManagedBackupDirectory) -> Unit): Boolean {
        stage = IosBackupCoordinationStage.NOT_STARTED
        errorDomain = null; errorCode = null
        underlyingErrorDomain = null; underlyingErrorCode = null; accessorInvocations = 0
        require(url.scheme == "file")
        var accessorFailed = false
        stage = IosBackupCoordinationStage.WAITING_FOR_ACCESSOR
        // The intent is ordinary exclusive writing coordination, not document merging: this accessor
        // adds and removes directory children. See [FoundationFileCoordination].
        val failure = coordination.coordinate(url) { coordinated ->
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
        failure?.let { error ->
            errorDomain = domain(error)
            errorCode = error.code
            // Inspect only the standard underlying NSError, never stringify or expose the userInfo map.
            val underlying = error.userInfo[NSUnderlyingErrorKey] as? NSError
            underlyingErrorDomain = underlying?.let { domain(it) }
            underlyingErrorCode = underlying?.code
            stage = IosBackupCoordinationStage.FOUNDATION_ERROR
        }
        if (failure == null && accessorInvocations == 0) stage = IosBackupCoordinationStage.MISSING_ACCESSOR
        return failure == null && !accessorFailed && accessorInvocations == 1
    }
    private fun domain(error: NSError): IosBackupCoordinationErrorDomain = when (error.domain) {
        NSCocoaErrorDomain -> IosBackupCoordinationErrorDomain.COCOA
        NSPOSIXErrorDomain -> IosBackupCoordinationErrorDomain.POSIX
        else -> IosBackupCoordinationErrorDomain.OTHER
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
