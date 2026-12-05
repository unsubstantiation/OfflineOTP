@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.fairuniversal.offlineotp.domain

import platform.Foundation.*
import kotlinx.cinterop.*
import kotlin.test.*

/**
 * Two layers, because this process can only do one of them.
 *
 * The coordinator's own state machine is exercised against a scripted [FileCoordination], so the
 * single-accessor rule, the duplicate/missing/error classification and the failure-closure semantics are
 * asserted wherever the tests run. The Foundation execution path is *not* asserted here any more:
 * `NSFileCoordinator` is served by the platform's coordination service, which answers a process it can
 * attribute to a container, and a bare `simctl spawn`-launched test executable is not one — it creates
 * and writes files (the diagnostic probe below proves that) while every coordination call returns Cocoa
 * 512 with the accessor never invoked. Demanding success here is what kept this suite red for weeks.
 *
 * The write/readback/prune proof therefore lives in the app-hosted XCTest
 * `ios/App/Tests/SharedCoordinatedBackupTests.swift`, which runs inside a container. What remains here
 * is the half that is true in *either* environment, and it is not a skip: if the service refuses, the
 * product must fail closed and must not write, which is asserted below.
 */
class AppleBackupCoordinatorTest {
    private class Admission(var allowed: Boolean = true) : BackupWorkAdmission {
        override fun active() = allowed
    }

    private val fixtureUrl = NSURL.fileURLWithPath("/fixture/backup", isDirectory = true)
    private val managedFileUrl = NSURL.fileURLWithPath("/fixture/backup/managed.aes")

    /** Stands in for Foundation: runs the same callback with the same freedom to call it zero, one or many times. */
    private class ScriptedCoordination(
        private val body: (NSURL, (NSURL?) -> Unit) -> NSError?
    ) : FileCoordination {
        var calls = 0
            private set

        override fun coordinate(url: NSURL, accessor: (NSURL?) -> Unit): NSError? {
            calls++
            return body(url, accessor)
        }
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

    @Test fun aSingleAccessorCallCompletes() {
        var accessorRuns = 0
        val coordination = ScriptedCoordination { _, accessor ->
            accessor(managedFileUrl)
            null
        }
        val coordinator = IosBackupDirectoryCoordinator(fixtureUrl, coordination)
        assertTrue(coordinator.coordinate { accessorRuns++ })
        assertEquals(1, accessorRuns)
        assertEquals(1, coordinator.accessorInvocations)
        assertEquals(IosBackupCoordinationStage.COMPLETED, coordinator.stage)
        assertNull(coordinator.errorDomain)
        assertNull(coordinator.errorCode)
        assertEquals(1, coordination.calls)
    }

    @Test fun duplicateAccessorInvocationsFailClosed() {
        var accessorRuns = 0
        val coordinator = IosBackupDirectoryCoordinator(fixtureUrl, ScriptedCoordination { _, accessor ->
            accessor(managedFileUrl)
            accessor(managedFileUrl)
            null
        })
        assertFalse(coordinator.coordinate { accessorRuns++ })
        assertEquals(1, accessorRuns, "A duplicate accessor must not run the body twice")
        assertEquals(IosBackupCoordinationStage.DUPLICATE_ACCESSOR, coordinator.stage)
        assertEquals(2, coordinator.accessorInvocations)
    }

    @Test fun aMissingAccessorFailsClosed() {
        val coordinator = IosBackupDirectoryCoordinator(fixtureUrl, ScriptedCoordination { _, _ -> null })
        assertFalse(coordinator.coordinate { fail("no accessor was supplied") })
        assertEquals(0, coordinator.accessorInvocations)
        assertEquals(IosBackupCoordinationStage.MISSING_ACCESSOR, coordinator.stage)
    }

    @Test fun aFoundationErrorIsRecordedAndFailsClosed() {
        val coordinator = IosBackupDirectoryCoordinator(fixtureUrl, ScriptedCoordination { _, _ ->
            NSError.errorWithDomain(NSCocoaErrorDomain, 512, null)
        })
        assertFalse(coordinator.coordinate { fail("an errored coordination must not run the body") })
        assertEquals(IosBackupCoordinationStage.FOUNDATION_ERROR, coordinator.stage)
        assertEquals(IosBackupCoordinationErrorDomain.COCOA, coordinator.errorDomain)
        assertEquals(512L, coordinator.errorCode)
        assertNull(coordinator.underlyingErrorDomain)
        assertNull(coordinator.underlyingErrorCode)
        assertEquals(0, coordinator.accessorInvocations)
    }

    @Test fun aNonFileCoordinatedUrlFailsClosed() {
        val coordinator = IosBackupDirectoryCoordinator(fixtureUrl, ScriptedCoordination { _, accessor ->
            accessor(checkNotNull(NSURL.URLWithString("https://example.invalid/backup")))
            null
        })
        assertFalse(coordinator.coordinate { fail("an invalid coordinated URL must not run the body") })
        assertEquals(IosBackupCoordinationStage.INVALID_URL, coordinator.stage)
    }

    @Test fun accessorExceptionFailsClosedAndCoordinatorCanBeReused() {
        val coordinator = IosBackupDirectoryCoordinator(fixtureUrl, ScriptedCoordination { _, accessor ->
            accessor(managedFileUrl)
            null
        })
        assertFalse(coordinator.coordinate { throw IllegalStateException("accessor failure") })
        assertEquals(1, coordinator.accessorInvocations)
        assertEquals(IosBackupCoordinationStage.ACCESSOR_FAILED, coordinator.stage)
        assertNull(coordinator.errorDomain)
        var calls = 0
        assertTrue(coordinator.coordinate { calls++ })
        assertEquals(1, calls)
        assertEquals(1, coordinator.accessorInvocations, "Each coordination resets the invocation count")
        assertEquals(IosBackupCoordinationStage.COMPLETED, coordinator.stage)
        assertNull(coordinator.errorDomain)
        assertNull(coordinator.errorCode)
        assertNull(coordinator.underlyingErrorDomain)
        assertNull(coordinator.underlyingErrorCode)
    }

    @Test fun nonFileUrlIsRejectedWithoutInvokingAccessor() {
        val coordination = ScriptedCoordination { _, accessor -> accessor(managedFileUrl); null }
        val coordinator = IosBackupDirectoryCoordinator(
            checkNotNull(NSURL.URLWithString("https://example.invalid/backup")), coordination)
        var calls = 0
        assertFailsWith<IllegalArgumentException> { coordinator.coordinate { calls++ } }
        assertEquals(0, calls)
        assertEquals(0, coordinator.accessorInvocations)
        assertEquals(0, coordination.calls, "A non-file URL must never reach Foundation")
    }

    /**
     * The one test that touches the real service. It must hold in both environments, so it asserts
     * whichever one this is: coordination ran, in which case the whole managed path must work; or the
     * service refused, in which case nothing may be written and the facade must report failure.
     *
     * The success half also runs, unconditionally, in the app-hosted XCTest — that is where it is a
     * required outcome rather than a possibility.
     */
    @Test fun realFoundationCoordinationWritesOrFailsClosedWithoutWriting() {
        requireTestBundleIdentity()
        val root = simulatorFixture()
        try {
            val url = NSURL.fileURLWithPath(root, isDirectory = true)
            val bytes = byteArrayOf(7, 8, 9)
            val service = IosCoordinatedAutomaticBackup()
            val name = checkNotNull(AutomaticBackupExecutor().name(1, NSUUID().UUIDString.lowercase(), "aes"))
            val nativeCoordinator = IosBackupDirectoryCoordinator(url)
            var accessorCalled = false
            var saved = false
            val coordinated = nativeCoordinator.coordinate { directory ->
                accessorCalled = true
                saved = AutomaticBackupExecutor().write(directory, Admission(), name, bytes, 2, "aes").saved
            }
            val directory = IosManagedBackupDirectory(root)
            if (coordinated) {
                assertTrue(accessorCalled, "Coordinated=true implies the accessor ran")
                assertEquals(1, nativeCoordinator.accessorInvocations)
                assertEquals(IosBackupCoordinationStage.COMPLETED, nativeCoordinator.stage)
                assertNull(nativeCoordinator.errorDomain)
                assertTrue(saved, "A coordinated write must be saved")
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
            } else {
                // Not a skip: the refusal itself has required behaviour, and it is asserted here.
                assertFalse(accessorCalled, "A refused coordination must not run the accessor")
                assertEquals(0, nativeCoordinator.accessorInvocations)
                assertTrue(nativeCoordinator.stage == IosBackupCoordinationStage.FOUNDATION_ERROR ||
                        nativeCoordinator.stage == IosBackupCoordinationStage.MISSING_ACCESSOR,
                    "A refusal is classified, not guessed: stage=${nativeCoordinator.stage}, " +
                        "errorDomain=${nativeCoordinator.errorDomain}, errorCode=${nativeCoordinator.errorCode}, " +
                        "isolation=[${coordinationDiagnostics(root)}]")
                assertTrue(directory.regularNames().isEmpty(), "A refused coordination must not write")
                assertFalse(service.write(url, Admission(), bytes, 2, "aes"), "Refused coordination must fail closed")
                assertTrue(directory.regularNames().isEmpty(), "The facade must not write either")
            }
        } finally { NSFileManager.defaultManager.removeItemAtPath(root, null) }
    }
}
