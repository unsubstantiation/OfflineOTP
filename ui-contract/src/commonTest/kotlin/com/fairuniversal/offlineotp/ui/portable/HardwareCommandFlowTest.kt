package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class HardwareCommandFlowTest {
    private class Port : HardwareCommandAuthority {
        var epoch = 9L
        var allowed = true
        override fun generation() = epoch
        override fun authorized() = allowed
    }
    private val words = VaultHardwareStrings()

    @Test fun sharedAdmissionRejectsStaleRevokedAndFailingAuthority() {
        val port = Port()
        assertTrue(HardwareCommandAdmission.current(port, 9))
        port.epoch = 10
        assertFalse(HardwareCommandAdmission.current(port, 9))
        port.allowed = false
        assertFalse(HardwareCommandAdmission.current(port, 10))
        val unavailable = object : HardwareCommandAuthority {
            override fun generation() = 9L
            override fun authorized(): Boolean = error("authority unavailable")
        }
        assertFalse(HardwareCommandAdmission.current(unavailable, 9))
    }
    @Test fun hotpRequiresFreshConsentAndMutationRetiresAccountsBeforeTransport() {
        val port = Port()
        val flow = HardwareOathCommandFlow(9)
        assertEquals(0L, flow.begin(port, HardwareOathOperation.READ, true, false, 0))
        val ticket = flow.begin(port, HardwareOathOperation.READ, true, true, 0)
        assertTrue(ticket != 0L)
        assertFalse(flow.retireAccounts)
        assertEquals(0L, flow.begin(port, HardwareOathOperation.DELETE, false, false, 0))
        val done = flow.complete(ticket, port, HardwareOperationOutcome.CANCELED, false, null, words)
        assertTrue(done.accepted)
        assertTrue(done.clearAccounts)
        assertEquals(words.hotpUncertain, done.message)
        assertEquals(0L, flow.begin(port, HardwareOathOperation.READ, true, false, 0))
        val next = flow.begin(port, HardwareOathOperation.RENAME, false, false, 0)
        assertTrue(flow.retireAccounts)
        assertFalse(flow.complete(ticket, port, HardwareOperationOutcome.SUCCESS, false, null, words).accepted)
        assertTrue(flow.busy)
        assertTrue(flow.complete(next, port, HardwareOperationOutcome.SUCCESS, true, null, words).clearAccounts)
    }
    @Test fun closeReportsIrreversibleUncertaintyOnceAndRejectsLateResult() {
        for ((operation, counter, expected) in listOf(
            Triple(HardwareOathOperation.DELETE, false, words.deleteUncertain),
            Triple(HardwareOathOperation.RENAME, false, words.renameUncertain),
            Triple(HardwareOathOperation.READ, true, words.hotpUncertain))) {
            val port = Port()
            val flow = HardwareOathCommandFlow(9)
            val ticket = flow.begin(port, operation, counter, true, 0)
            assertEquals(expected, flow.close(words))
            assertNull(flow.close(words))
            assertFalse(flow.complete(ticket, port, HardwareOperationOutcome.SUCCESS, false, null, words).accepted)
        }
    }
    @Test fun inactiveDeliveryRetiresResultsButFreshReadCanRetry() {
        val port = Port()
        val flow = HardwareOathCommandFlow(9)
        val ticket = flow.begin(port, HardwareOathOperation.READ, false, false, 0)
        port.allowed = false
        val stale = flow.complete(ticket, port, HardwareOperationOutcome.SUCCESS, false, null, words)
        assertFalse(stale.accepted)
        assertTrue(stale.clearAccounts)
        assertFalse(flow.busy)
        port.allowed = true
        assertTrue(flow.begin(port, HardwareOathOperation.READ, false, false, 0) != 0L)
    }
    @Test fun onlySuccessfulReadsCanPublishCodesAndOldTicketsCannotRetireNewResults() {
        for (operation in HardwareOathOperation.values()) {
            for (outcome in HardwareOperationOutcome.values()) {
                for (error in listOf<String?>(null, "safe native failure")) {
                    val port = Port()
                    val flow = HardwareOathCommandFlow(9)
                    val ticket = flow.begin(port, operation, false, false, 0)
                    val result = flow.complete(ticket, port, outcome, false, error, words)
                    assertTrue(result.accepted)
                    val success = outcome == HardwareOperationOutcome.SUCCESS && error == null
                    assertEquals(success && operation == HardwareOathOperation.READ, result.publishCode)
                    assertEquals(!success || operation != HardwareOathOperation.READ, result.clearAccounts)
                    val next = flow.begin(port, HardwareOathOperation.READ, false, false, 0)
                    assertTrue(next != 0L)
                    val old = flow.complete(ticket, port, HardwareOperationOutcome.SUCCESS, false, null, words)
                    assertFalse(old.accepted)
                    assertFalse(old.clearAccounts)
                    assertFalse(old.publishCode)
                    assertTrue(flow.busy)
                }
            }
        }
    }
    @Test fun seedCopyRequiresExplicitConsentAndFreshSnapshotBeforeSuccess() {
        val port = Port()
        val flow = HardwareSeedCopyFlow(9, 3)
        assertFalse(flow.select(port, 3))
        assertTrue(flow.select(port, 1))
        assertFalse(flow.beginWrite(port, 0, false))
        assertTrue(flow.select(port, 2))
        assertTrue(flow.beginWrite(port, 0, true))
        assertFalse(flow.select(port, 0))
        assertFalse(flow.beginWrite(port, 0, true))
        assertFalse(flow.complete(port, HardwareSeedCopyOutcome.COPIED))
        assertTrue(flow.start(port))
        assertFalse(flow.start(port))
        assertTrue(flow.complete(port, HardwareSeedCopyOutcome.COPIED))
        assertEquals(HardwareSeedCopyStage.COPIED, flow.phase)
        assertEquals(words.seedDone, flow.completionMessage("ignored after success", words))
        assertFalse(flow.complete(port, HardwareSeedCopyOutcome.COPIED))
        assertFalse(flow.beginWrite(port, 0, true))
    }
    @Test fun seedCopyCannotRetryAnUncertainWriteAndCancellationWarnsOnce() {
        val port = Port()
        val flow = HardwareSeedCopyFlow(9, 1)
        assertTrue(flow.select(port, 0))
        assertTrue(flow.beginWrite(port, 0, true))
        assertTrue(flow.start(port))
        assertEquals(words.seedUncertain, flow.close(words))
        assertNull(flow.close(words))
        assertFalse(flow.complete(port, HardwareSeedCopyOutcome.COPIED))
        val second = HardwareSeedCopyFlow(9, 1)
        assertTrue(second.select(port, 0))
        assertTrue(second.beginWrite(port, 0, true))
        assertTrue(second.complete(port, HardwareSeedCopyOutcome.UNCERTAIN))
        assertEquals(HardwareSeedCopyStage.FAILED, second.phase)
        assertEquals(words.seedUncertain, second.completionMessage(null, words))
        assertEquals("safe transport failure", second.completionMessage("safe transport failure", words))
        assertFalse(second.beginWrite(port, 0, true))
    }
    @Test fun seedFeedbackUsesOneStagePolicyForNativeResultsAndProgress() {
        for (phase in HardwareSeedCopyStage.values()) {
            val expected = when (phase) {
                HardwareSeedCopyStage.SELECT, HardwareSeedCopyStage.CONFIRM -> null
                HardwareSeedCopyStage.WRITING -> "working"
                HardwareSeedCopyStage.COPIED -> "copied"
                HardwareSeedCopyStage.FAILED -> "uncertain"
                HardwareSeedCopyStage.NO_KEY -> "missing"
            }
            assertEquals(expected, HardwareSeedCopyPresentation.message(phase, "working", "copied", "uncertain", "missing"))
        }
    }
    @Test fun expiredSeedSnapshotNeverStartsTransport() {
        val port = Port()
        val flow = HardwareSeedCopyFlow(9, 1)
        assertTrue(flow.select(port, 0))
        assertTrue(flow.beginWrite(port, 0, true))
        port.epoch++
        assertFalse(flow.start(port))
        assertEquals(HardwareSeedCopyStage.FAILED, flow.phase)
        assertFalse(flow.complete(port, HardwareSeedCopyOutcome.COPIED))
    }
    @Test fun terminalHardwareStagesDoNotReenableTransportRows() {
        val surfaces = VaultHardwareSurfaces()
        val summary = PortableHardwareSummary().apply {
            supportedNfc = true; supportedUsb = true
            enrollmentPhase = HardwareEnrollmentStage.ENROLLED
            copyPhase = HardwareSeedCopyStage.COPIED
            copyIndex = 0
        }
        val enrollment = surfaces.enroll(summary).sections.flatMap { it.rows }
        assertTrue(enrollment.filter { it.key == "hardwareEnrollNFC" || it.key == "hardwareEnrollUSB" }.all { !it.enabled })
        val copy = surfaces.seedCopy(summary).sections.flatMap { it.rows }
        assertTrue(copy.filter { it.key == "hardwareSeedNFC" || it.key == "hardwareSeedUSB" }.all { !it.enabled })
    }
    @Test fun enrollmentReservesBeforeCallbacksBindsPostLockGenerationAndCompletesOnce() {
        val port = Port()
        val flow = HardwareEnrollmentFlow(9)
        val ticket = flow.reserve(port, 4)
        assertTrue(ticket != 0L)
        assertTrue(flow.busy)
        assertEquals(0L, flow.reserve(port, 0))
        assertFalse(flow.beginCompletion(ticket, port))
        port.epoch++ // Native lock transition deliberately retires the source session.
        assertTrue(flow.start(ticket, port.epoch, true))
        assertFalse(flow.start(ticket, port.epoch, true))
        assertFalse(flow.complete(ticket, port, true))
        assertTrue(flow.beginCompletion(ticket, port))
        assertFalse(flow.beginCompletion(ticket, port))
        assertTrue(flow.complete(ticket, port, true))
        assertFalse(flow.complete(ticket, port, true))
        assertEquals(HardwareEnrollmentStage.ENROLLED, flow.phase)
        assertEquals(words.enrollDone, flow.completionMessage(true, null, words))
    }
    @Test fun enrollmentCancellationAndGenerationChangeRejectEnvelopeInstallation() {
        val port = Port()
        val flow = HardwareEnrollmentFlow(9)
        val ticket = flow.reserve(port, 0)
        assertTrue(flow.start(ticket, 9, true))
        port.epoch++
        assertFalse(flow.beginCompletion(ticket, port))
        flow.close()
        assertFalse(flow.beginCompletion(ticket, port))
        assertFalse(flow.complete(ticket, port, true))
        assertFalse(flow.busy)
    }
    @Test fun enrollmentPersistenceCannotPublishAfterRevocationOrReentrantDismissal() {
        for (change in listOf("generation", "authorization", "close", "throw")) {
            val port = Port()
            val flow = HardwareEnrollmentFlow(9)
            val ticket = flow.reserve(port, 0)
            assertTrue(flow.start(ticket, 9, true))
            assertTrue(flow.beginCompletion(ticket, port))
            val completionPort = object : HardwareCommandAuthority {
                override fun generation() = port.epoch
                override fun authorized(): Boolean {
                    assertFalse(flow.complete(ticket, this, true))
                    when (change) {
                        "generation" -> port.epoch++
                        "authorization" -> port.allowed = false
                        "close" -> flow.close()
                        "throw" -> throw IllegalStateException("redacted")
                    }
                    return port.allowed
                }
            }
            assertFalse(flow.complete(ticket, completionPort, true))
            assertFalse(flow.complete(ticket, port, true))
            assertFalse(flow.busy)
            assertNotEquals(HardwareEnrollmentStage.ENROLLED, flow.phase)
        }
    }
    @Test fun nativeAuthorityCannotReenterOrReviveAClosedEnrollment() {
        val flow = HardwareEnrollmentFlow(9)
        val port = object : HardwareCommandAuthority {
            override fun generation() = 9L
            override fun authorized(): Boolean {
                assertEquals(0L, flow.reserve(this, 0))
                flow.close()
                return true
            }
        }
        assertEquals(0L, flow.reserve(port, 0))
        assertEquals(HardwareEnrollmentStage.INPUT, flow.phase)
    }
}
