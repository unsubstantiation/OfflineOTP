@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.fairuniversal.offlineotp.domain

import platform.Foundation.*
import kotlinx.cinterop.*
import kotlin.test.*

/** Requires Apple Foundation/provider execution; host policy tests are not a substitute. */
class AppleBackupCoordinatorTest {
    private class Admission(var allowed: Boolean = true) : BackupWorkAdmission {
        override fun active() = allowed
    }
    private fun requireTestBundleIdentity() {
        assertEquals("com.fairuniversal.offlineotp.domain.tests", NSBundle.mainBundle.bundleIdentifier,
            "Foundation coordination tests require the test executable's embedded bundle identity")
    }

    /** A bare simctl-spawned executable may inherit a host TMPDIR. Direct POSIX IO can
     * succeed there while the simulator's coordination service cannot access the same URL.
     * These simulator integration fixtures must live under its explicit user home. Never
     * silently fall back to the host temporary directory if the simulator home is missing.
     */
    private fun simulatorFixture(): String {
        val home = NSProcessInfo.processInfo.environment["CFFIXED_USER_HOME"] as? String
        check(!home.isNullOrBlank() && home.startsWith('/') && '\u0000' !in home) {
            "Coordination integration tests require a simulator user home"
        }
        val canonicalHome = checkNotNull(NSURL.fileURLWithPath(home, isDirectory = true)
            .URLByResolvingSymlinksInPath?.path).trimEnd('/')
        check(canonicalHome.isNotEmpty() && NSFileManager.defaultManager.fileExistsAtPath(canonicalHome)) {
            "Simulator user home must exist"
        }
        val root = "$canonicalHome/Library/Caches/offlineotp-coordination-${NSUUID().UUIDString}"
        check(NSFileManager.defaultManager.createDirectoryAtPath(root, true, null, null))
        return root
    }

    /** Failure-only isolation probes in this disposable test directory. They never replace the
     * production coordinator or authorize a backup. Emit fixed labels/counters only: NSError
     * descriptions, userInfo, URLs and environment values can contain private filesystem paths.
     */
    private fun coordinationDiagnostics(root: String): String = try { memScoped {
        fun probe(url: NSURL): String {
            val error = alloc<ObjCObjectVar<NSError?>>()
            error.value = null
            var calls = 0
            NSFileCoordinator(filePresenter = null).coordinateWritingItemAtURL(url, options = 0uL,
                error = error.ptr) { calls++ }
            val failure = error.value
            val domain = when (failure?.domain) {
                null -> "NONE"
                NSCocoaErrorDomain -> "COCOA"
                NSPOSIXErrorDomain -> "POSIX"
                else -> "OTHER"
            }
            return "calls=$calls/domain=$domain/code=${failure?.code}"
        }
        val directory = NSURL.fileURLWithPath(root, isDirectory = true)
        val canonical = checkNotNull(directory.URLByResolvingSymlinksInPath)
        val probePath = "$root/foundation-coordination-probe"
        val created = NSFileManager.defaultManager.createFileAtPath(probePath, NSData(), null)
        try {
            val environment = NSProcessInfo.processInfo.environment
            val simulatorHome = environment["CFFIXED_USER_HOME"] as? String
            val temporary = NSTemporaryDirectory()
            val homeMatchesTemp = simulatorHome?.let { temporary.startsWith(it.trimEnd('/') + "/") }
            val canonicalHome = simulatorHome?.let { NSURL.fileURLWithPath(it, isDirectory = true)
                .URLByResolvingSymlinksInPath?.path?.trimEnd('/') }
            val rootUnderHome = canonicalHome?.let { root.startsWith("$it/") }
            val directoryProbe = probe(directory)
            val canonicalProbe = probe(canonical)
            val fileProbe = if (created) probe(NSURL.fileURLWithPath(probePath)) else "not-created"
            "directDirectory=[$directoryProbe], canonicalDirectory=[$canonicalProbe], " +
                "directFile=[$fileProbe], canonicalPathChanged=${canonical.path != directory.path}, " +
                "simulatorHomePresent=${simulatorHome != null}, tempUnderSimulatorHome=$homeMatchesTemp, " +
                "fixtureUnderSimulatorHome=$rootUnderHome"
        } finally { if (created) NSFileManager.defaultManager.removeItemAtPath(probePath, null) }
    } } catch (_: Exception) { "diagnostic-probe-failed" }

    @Test fun realLocalDirectoryCoordinationWritesVerifiesAndPrunes() {
        requireTestBundleIdentity()
        val root = simulatorFixture()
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
            val diagnostics = if (coordinated && accessorCalled && saved) "not-needed" else coordinationDiagnostics(root)
            assertTrue(coordinated && accessorCalled && saved,
                "Coordinated local write must succeed: coordinated=$coordinated, accessorCalled=$accessorCalled, " +
                    "stage=$stage, failure=$executionFailure, nativeStage=${nativeCoordinator.stage}, " +
                    "nativeInvocations=${nativeCoordinator.accessorInvocations}, " +
                    "errorDomain=${nativeCoordinator.errorDomain}, errorCode=${nativeCoordinator.errorCode}, " +
                    "underlyingDomain=${nativeCoordinator.underlyingErrorDomain}, underlyingCode=${nativeCoordinator.underlyingErrorCode}, " +
                    "isolation=[$diagnostics]")
            assertEquals(1, nativeCoordinator.accessorInvocations)
            assertEquals(IosBackupCoordinationStage.COMPLETED, nativeCoordinator.stage)
            assertNull(nativeCoordinator.errorDomain)
            assertNull(nativeCoordinator.underlyingErrorDomain)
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

    @Test fun accessorExceptionFailsClosedAndCoordinatorCanBeReused() {
        requireTestBundleIdentity()
        val root = simulatorFixture()
        try {
            val coordinator = IosBackupDirectoryCoordinator(NSURL.fileURLWithPath(root, isDirectory = true))
            assertFalse(coordinator.coordinate { throw IllegalStateException("accessor failure") })
            assertEquals(1, coordinator.accessorInvocations,
                "Foundation must reach the accessor before this test exercises exception containment; " +
                    if (coordinator.accessorInvocations == 0) coordinationDiagnostics(root) else "accessor-called")
            assertEquals(IosBackupCoordinationStage.ACCESSOR_FAILED, coordinator.stage)
            assertNull(coordinator.errorDomain)
            var calls = 0
            assertTrue(coordinator.coordinate { calls++ })
            assertEquals(1, calls)
            assertEquals(1, coordinator.accessorInvocations)
            assertEquals(IosBackupCoordinationStage.COMPLETED, coordinator.stage)
            assertNull(coordinator.errorDomain)
            assertNull(coordinator.errorCode)
            assertNull(coordinator.underlyingErrorDomain)
            assertNull(coordinator.underlyingErrorCode)
        } finally { NSFileManager.defaultManager.removeItemAtPath(root, null) }
    }

    @Test fun nonFileUrlIsRejectedWithoutInvokingAccessor() {
        val coordinator = IosBackupDirectoryCoordinator(checkNotNull(NSURL.URLWithString("https://example.invalid/backup")))
        var calls = 0
        assertFailsWith<IllegalArgumentException> { coordinator.coordinate { calls++ } }
        assertEquals(0, calls)
        assertEquals(0, coordinator.accessorInvocations)
    }

}
