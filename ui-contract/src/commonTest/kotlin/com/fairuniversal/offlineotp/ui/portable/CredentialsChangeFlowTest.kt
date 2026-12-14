package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CredentialsChangeFlowTest {
    private class Port : CredentialsChangePort {
        var epoch = 1L
        var active = true
        var callback: () -> Unit = {}
        var duringGeneration: () -> Unit = {}
        override fun generation(): Long { duringGeneration(); return epoch }
        override fun authorized(): Boolean { callback(); return active }
    }
    private fun begin(flow: CredentialsChangeFlow) = flow.begin(AuthenticationMethod.PASSWORD, VaultEncryptionMethod.PASSWORD, "password")
    @Test fun admissionValidatesAndAllowsOnlyOneActiveRequest() {
        val flow = CredentialsChangeFlow(Port())
        assertNull(flow.begin(AuthenticationMethod.NONE, VaultEncryptionMethod.PASSWORD, ""))
        assertNull(flow.begin(AuthenticationMethod.PASSWORD, VaultEncryptionMethod.PASSWORD, "short"))
        val ticket = assertNotNull(begin(flow)); assertTrue(flow.busy)
        assertNull(begin(flow))
        assertNotNull(flow.complete(ticket, SecurityOperationOutcome.SUCCESS, true))
        assertFalse(flow.busy)
        assertNull(flow.complete(ticket, SecurityOperationOutcome.SUCCESS, true))
        assertNotNull(begin(flow))
    }
    @Test fun staleCompletionCannotConsumeNewerRequest() {
        val flow = CredentialsChangeFlow(Port()); val first = assertNotNull(begin(flow))
        flow.complete(first, SecurityOperationOutcome.CHANGE_FAILURE, false)
        val second = assertNotNull(begin(flow))
        assertNull(flow.complete(first, SecurityOperationOutcome.SUCCESS, true))
        assertTrue(flow.owns(second)); assertTrue(flow.busy)
    }
    @Test fun replacedSessionAndClosedLifetimeRejectResultPublication() {
        val port = Port(); val flow = CredentialsChangeFlow(port); val ticket = assertNotNull(begin(flow))
        port.epoch++
        assertNull(flow.complete(ticket, SecurityOperationOutcome.SUCCESS, true)); assertFalse(flow.busy)
        val next = assertNotNull(begin(flow)); flow.close()
        assertNull(flow.complete(next, SecurityOperationOutcome.SUCCESS, true)); assertNull(begin(flow))
    }
    @Test fun capabilityCallbacksCannotReenterOrPublishAfterClose() {
        val port = Port(); val flow = CredentialsChangeFlow(port)
        port.callback = { assertNull(begin(flow)) }
        val ticket = assertNotNull(begin(flow))
        port.callback = { assertNull(begin(flow)); flow.close() }
        assertNull(flow.complete(ticket, SecurityOperationOutcome.SUCCESS, true))
    }
    @Test fun taskCreationFailureReleasesRequestForRetry() {
        val flow = CredentialsChangeFlow(Port()); val ticket = assertNotNull(begin(flow))
        val completion = assertNotNull(flow.complete(ticket, SecurityOperationOutcome.TASK_CREATION_FAILED, false))
        assertFalse(completion.publishReplacementKey); assertNotNull(completion.feedback)
        assertNotNull(begin(flow))
    }
    @Test fun capabilityExceptionsRejectAdmissionAndReleaseCompletedRequestForRetry() {
        val port = Port(); val flow = CredentialsChangeFlow(port)
        port.callback = { error("unavailable") }
        assertNull(begin(flow)); assertFalse(flow.busy)
        port.callback = {}
        val ticket = assertNotNull(begin(flow))
        port.callback = { error("completion unavailable") }
        assertNull(flow.complete(ticket, SecurityOperationOutcome.SUCCESS, true))
        assertFalse(flow.busy); assertFalse(flow.owns(ticket))
        port.callback = {}
        assertNotNull(begin(flow))
    }

    @Test fun generationCallbackCannotPublishAfterClosingTheOwner() {
        val port = Port(); val flow = CredentialsChangeFlow(port)
        val ticket = assertNotNull(begin(flow))
        port.duringGeneration = { flow.close() }
        assertNull(flow.complete(ticket, SecurityOperationOutcome.SUCCESS, true))
        assertFalse(flow.owns(ticket)); assertFalse(flow.busy)
    }

}
