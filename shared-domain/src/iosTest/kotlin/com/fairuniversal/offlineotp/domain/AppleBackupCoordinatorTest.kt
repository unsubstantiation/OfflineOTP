@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.domain

import platform.Foundation.*
import kotlin.test.*

/** Requires Apple Foundation/provider execution; host policy tests are not a substitute. */
class AppleBackupCoordinatorTest {
    private class Admission(var allowed: Boolean = true) : BackupWorkAdmission {
        override fun active() = allowed
    }
    @Test fun realLocalDirectoryCoordinationWritesVerifiesAndPrunes() {
        val root = NSTemporaryDirectory() + "offlineotp-coordination-" + NSUUID().UUIDString
        check(NSFileManager.defaultManager.createDirectoryAtPath(root, true, null, null))
        try {
            val url = NSURL.fileURLWithPath(root, isDirectory = true)
            val service = IosCoordinatedAutomaticBackup()
            val bytes = byteArrayOf(7, 8, 9)
            assertTrue(service.write(url, Admission(), bytes, 2, "aes"))
            val directory = IosManagedBackupDirectory(root)
            val names = directory.regularNames()
            assertEquals(1, names.size)
            assertContentEquals(bytes, directory.read(names.single()))
            assertFalse(service.write(url, Admission(false), bytes, 1, "aes"))
            assertEquals(names, directory.regularNames())
            assertTrue(service.prune(url, Admission(), 1, "aes"))
        } finally { NSFileManager.defaultManager.removeItemAtPath(root, null) }
    }
}
