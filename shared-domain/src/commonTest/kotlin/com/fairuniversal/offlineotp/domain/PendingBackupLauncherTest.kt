package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class PendingBackupLauncherTest {
    private class Port : PendingBackupLaunchPort {
        var state = PendingBackupAvailability(true, true, false, false, false, false, true)
        var claims = 0; var releases = 0; var completions = 0; var starts = 0; var cancellations = 0
        var admitted = true; var failClaim = false; var failPrepare = false; var failStart = false; var failComplete = false
        var finishInPrepare = false; var mode: PendingBackupMode? = null
        var completion: ((Boolean) -> Unit)? = null
        val failures = mutableListOf<PendingBackupLaunchFailure>()
        override fun claim(): Boolean { claims++; check(!failClaim); return admitted }
        override fun release() { releases++ }
        override fun complete() { completions++; check(!failComplete) }
        override fun availability() = state
        override fun failed(reason: PendingBackupLaunchFailure) { failures.add(reason) }
        override fun prepare(mode: PendingBackupMode, finished: (Boolean) -> Unit): PendingBackupTask {
            check(!failPrepare); this.mode = mode; completion = finished
            if (finishInPrepare) finished(false)
            return object : PendingBackupTask {
                override fun start() { starts++; check(!failStart) }
                override fun cancel() { cancellations++; finished(false) }
            }
        }
    }
    private val mutex = object : AutomaticBackupMutex {
        var held = false
        override fun lock() { check(!held); held = true }
        override fun unlock() { check(held); held = false }
    }
    private val launcher = PendingBackupLauncher(mutex)
    @Test fun duplicateClaimNeverAcquiresResourcesOrReleasesSomeoneElsesClaim() {
        val port = Port().apply { admitted = false }
        launcher.launch(port)
        assertEquals(1, port.claims); assertEquals(0, port.releases); assertEquals(0, port.starts)
        assertNull(port.completion); assertTrue(port.failures.isEmpty())
    }
    @Test fun choosesEachModeAndCompletesExactlyOnceAfterSuccess() {
        val states = listOf(
            PendingBackupAvailability(true, true, true, true, true, true, true),
            PendingBackupAvailability(true, true, false, true, true, true, true),
            PendingBackupAvailability(true, true, false, false, true, true, true))
        for ((index, mode) in PendingBackupMode.entries.withIndex()) {
            val port = Port().apply { state = states[index] }
            launcher.launch(port)
            assertEquals(mode, port.mode); assertEquals(1, port.starts); assertEquals(0, port.releases)
            port.completion!!(true); port.completion!!(false); port.completion!!(true)
            assertEquals(1, port.completions); assertEquals(1, port.releases)
            assertFalse(mutex.held)
        }
    }
    @Test fun failureReleasesWithoutCompletingSoRetryMarkerSurvives() {
        val port = Port(); launcher.launch(port)
        port.completion!!(false); port.completion!!(true)
        assertEquals(1, port.releases); assertEquals(0, port.completions)
    }
    @Test fun unavailableModesCannotFallBackToAnotherCredentialSource() {
        val states = listOf(
            PendingBackupAvailability(false, true, false, false, true, true, true),
            PendingBackupAvailability(true, false, true, true, true, true, true),
            PendingBackupAvailability(true, true, false, true, false, true, true),
            PendingBackupAvailability(true, true, false, false, false, false, false))
        for (state in states) {
            val port = Port().apply { this.state = state }; launcher.launch(port)
            assertEquals(listOf(PendingBackupLaunchFailure.UNAVAILABLE), port.failures)
            assertEquals(1, port.releases); assertNull(port.mode)
        }
    }
    @Test fun hardwareOnlyUnlockWaitsForPasswordWithoutConsumingMarker() {
        val port = Port().apply { state = PendingBackupAvailability(true, true, false, true, true, false, true) }
        launcher.launch(port)
        assertEquals(listOf(PendingBackupLaunchFailure.AWAITING_PASSWORD), port.failures)
        assertEquals(1, port.releases); assertEquals(0, port.completions); assertNull(port.mode)
    }
    @Test fun constructionAndQueueFailuresReleaseClaimAndCancelAnyPreparedTask() {
        for (prepare in listOf(true, false)) {
            val port = Port().apply { failPrepare = prepare; failStart = !prepare }
            launcher.launch(port)
            assertEquals(1, port.releases); assertEquals(0, port.completions)
            assertEquals(if (prepare) 0 else 1, port.cancellations)
            assertEquals(listOf(PendingBackupLaunchFailure.UNAVAILABLE), port.failures)
            port.completion?.invoke(true); assertEquals(0, port.completions)
        }
    }
    @Test fun synchronousCancellationInConstructionNeverStartsRevokedTask() {
        val port = Port().apply { finishInPrepare = true }; launcher.launch(port)
        assertEquals(0, port.starts); assertEquals(1, port.cancellations); assertEquals(1, port.releases)
    }
    @Test fun completionPersistenceFailureStillReleasesClaimAndNeverRetriesCompletion() {
        val port = Port().apply { failComplete = true }; launcher.launch(port)
        assertFails { port.completion!!(true) }
        assertEquals(1, port.releases); port.completion!!(true); assertEquals(1, port.completions)
    }
    @Test fun failedClaimDoesNotReleaseUnacquiredAuthority() {
        val port = Port().apply { failClaim = true }; launcher.launch(port)
        assertEquals(0, port.releases); assertEquals(listOf(PendingBackupLaunchFailure.UNAVAILABLE), port.failures)
    }
}
