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
            assertTrue(service.write(url, Admission(), bytes, 2, "aes"), "Coordinated local write must succeed")
            val directory = IosManagedBackupDirectory(root)
            val names = directory.regularNames()
            assertEquals(1, names.size, "Coordinated write must create one managed file")
            assertContentEquals(bytes, directory.read(names.single()), "Coordinated ciphertext readback must match")
            assertFalse(service.write(url, Admission(false), bytes, 1, "aes"), "Revoked admission must reject writing")
            assertEquals(names, directory.regularNames(), "Revoked write must leave managed files unchanged")
            assertTrue(service.prune(url, Admission(), 1, "aes"), "Coordinated local prune must succeed")
        } finally { NSFileManager.defaultManager.removeItemAtPath(root, null) }
    }
}
