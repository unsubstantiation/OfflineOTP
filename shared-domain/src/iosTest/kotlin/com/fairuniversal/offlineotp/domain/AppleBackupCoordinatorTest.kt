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
            // Record only fixed stage labels and the common failure enum, never paths or bytes.
            var stage = "accessor-not-called"
            var executionFailure: BackupExecutionFailure? = null
            var accessorCalled = false
            val nativeCoordinator = IosBackupDirectoryCoordinator(url)
            val coordinator = object : BackupDirectoryCoordinator {
                override fun coordinate(accessor: (ManagedBackupDirectory) -> Unit): Boolean =
                    nativeCoordinator.coordinate { native ->
                        accessorCalled = true
                        accessor(object : ManagedBackupDirectory {
                            override fun writeNew(name: String, bytes: ByteArray) {
                                stage = "writeNew"
                                native.writeNew(name, bytes)
                                stage = "writeNew-completed"
                            }
                            override fun read(name: String): ByteArray {
                                stage = "readback"
                                return native.read(name).also { stage = "readback-completed" }
                            }
                            override fun regularNames(): List<String> {
                                stage = "retention-list"
                                return native.regularNames().also { stage = "retention-list-completed" }
                            }
                            override fun removeRegular(name: String) {
                                stage = "retention-remove"
                                native.removeRegular(name)
                                stage = "retention-remove-completed"
                            }
                        })
                    }
            }
            // Keep the result before the coordinator collapses provider and executor failures to Boolean.
            val name = checkNotNull(AutomaticBackupExecutor().name(1, NSUUID().UUIDString.lowercase(), "aes"))
            var saved = false
            val coordinated = coordinator.coordinate { directory ->
                val result = AutomaticBackupExecutor().write(directory, Admission(), name, bytes, 2, "aes")
                executionFailure = result.failure
                saved = result.saved
            }
            assertTrue(coordinated && accessorCalled && saved,
                "Coordinated local write must succeed: coordinated=$coordinated, accessorCalled=$accessorCalled, " +
                    "stage=$stage, failure=$executionFailure, nativeStage=${nativeCoordinator.stage}, " +
                    "nativeInvocations=${nativeCoordinator.accessorInvocations}, " +
                    "errorDomain=${nativeCoordinator.errorDomain}, errorCode=${nativeCoordinator.errorCode}")
            val directory = IosManagedBackupDirectory(root)
            val names = directory.regularNames()
            assertEquals(1, names.size, "Coordinated write must create one managed file")
            assertContentEquals(bytes, directory.read(names.single()), "Coordinated ciphertext readback must match")
            assertTrue(service.write(url, Admission(), bytes, 2, "aes"), "Native write facade must succeed")
            val afterFacade = directory.regularNames()
            assertEquals(2, afterFacade.size, "Native facade must add a second verified file")
            assertFalse(service.write(url, Admission(false), bytes, 1, "aes"), "Revoked admission must reject writing")
            assertEquals(afterFacade.toSet(), directory.regularNames().toSet(), "Revoked write must leave managed files unchanged")
            assertTrue(service.prune(url, Admission(), 1, "aes"), "Coordinated local prune must succeed")
            assertEquals(1, directory.regularNames().size, "Coordinated prune must enforce retention")
        } finally { NSFileManager.defaultManager.removeItemAtPath(root, null) }
    }
}
