@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.domain

import platform.Foundation.*
import platform.posix.symlink
import kotlin.test.*

/** Must run on Apple CI; source presence/desktop port tests do not prove these operations work. */
class AppleAutomaticBackupTest {
    private class Admitted : BackupWorkAdmission { override fun active() = true }
    private val executor = AutomaticBackupExecutor()
    private fun name(stamp: Long) = executor.name(stamp, "00000000-0000-0000-0000-000000000000", "aes")!!
    @Test fun exclusiveProtectedWritesVerifyBeforePruningAndPreserveUnmanagedObjects() {
        val root = NSTemporaryDirectory() + "offlineotp-backup-" + NSUUID().UUIDString
        check(NSFileManager.defaultManager.createDirectoryAtPath(root, true, null, null))
        try {
            val path = IosAutomaticBackupServices().prepareDirectory(root)
            val directory = IosManagedBackupDirectory(path)
            val bytes = byteArrayOf(1, 2, 3)
            assertTrue(executor.write(directory, Admitted(), name(1), bytes, 2, "aes").saved)
            assertTrue(executor.write(directory, Admitted(), name(2), bytes, 2, "aes").saved)
            assertEquals(BackupExecutionFailure.WRITE_FAILED, executor.write(directory, Admitted(), name(2), byteArrayOf(9), 1, "aes").failure)
            assertContentEquals(bytes, directory.read(name(2)))
            val manual = "$path/manual.aes"
            IosAtomicFileStore(manual).writeAtomic(byteArrayOf(9))
            check(symlink(manual, "$path/${name(0)}") == 0)
            assertTrue(executor.write(directory, Admitted(), name(3), bytes, 1, "aes").saved)
            assertEquals(listOf(name(3)), directory.regularNames())
            assertTrue(NSFileManager.defaultManager.fileExistsAtPath("$path/${name(0)}"))
            assertContentEquals(byteArrayOf(9), IosAtomicFileStore(manual).read())
            assertFails { directory.read(name(0)) }
            directory.removeRegular(name(0)) // no symlink deletion, nor following to its target
            assertTrue(NSFileManager.defaultManager.fileExistsAtPath("$path/${name(0)}"))
        } finally { NSFileManager.defaultManager.removeItemAtPath(root, null) }
    }
    @Test fun preparationRejectsSymlinkManagedDirectory() {
        val root = NSTemporaryDirectory() + "offlineotp-backup-" + NSUUID().UUIDString
        check(NSFileManager.defaultManager.createDirectoryAtPath(root, true, null, null))
        try {
            check(symlink(root, "$root/OfflineOTP-automatic") == 0)
            assertFails { IosAutomaticBackupServices().prepareDirectory(root) }
        } finally { NSFileManager.defaultManager.removeItemAtPath(root, null) }
    }
}

class AppleBackupSessionResourceTest {
    @Test fun explicitSessionAndWorkerReferencesCloseTheDirectoryGrantExactlyOnce() {
        val root = NSTemporaryDirectory() + "offlineotp-session-lease-" + NSUUID().UUIDString
        check(NSFileManager.defaultManager.createDirectoryAtPath(root, true, null, null))
        try {
            val directory = IosBackupSessionDirectory(NSURL.fileURLWithPath(root, isDirectory = true))
            assertTrue(directory.retainForWorker())
            directory.releaseReference() // Session revocation; detached worker still holds the grant.
            assertTrue(directory.retainForWorker())
            directory.releaseReference()
            directory.releaseReference() // Worker completion is the final owner.
            assertFalse(directory.retainForWorker())
            directory.releaseReference() // Never stops security scope twice.
            assertFalse(directory.retainForWorker())
        } finally { NSFileManager.defaultManager.removeItemAtPath(root, null) }
    }
}
