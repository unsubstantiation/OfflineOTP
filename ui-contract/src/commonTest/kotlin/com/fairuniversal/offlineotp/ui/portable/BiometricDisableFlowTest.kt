package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BiometricDisableFlowTest {
    private class Port : BiometricDisablePort {
        var epoch = 1L
        var active = true
        var enrolled = true
        var succeeds = false
        var writes = 0
        var duringAuthorization: () -> Unit = {}
        var duringDisable: () -> Unit = {}
        override fun generation() = epoch
        override fun authorized(): Boolean { duringAuthorization(); return active }
        override fun enabled() = enrolled
        override fun disable(): Boolean { writes++; duringDisable(); return succeeds }
    }
    @Test fun unavailableDoesNotDeleteAndCancellationRevokesConfirmation() {
        val port = Port().also { it.enrolled = false }
        val unavailable = BiometricDisableFlow(port)
        assertFalse(unavailable.available); assertFalse(unavailable.confirm()); assertEquals(0, port.writes)
        port.enrolled = true
        val canceled = BiometricDisableFlow(port)
        canceled.close(); assertFalse(canceled.confirm()); assertEquals(0, port.writes)
    }
    @Test fun failedOrPartialDeletionCanRetryEvenAfterToggleIsOff() {
        val port = Port(); val flow = BiometricDisableFlow(port)
        port.duringDisable = { port.enrolled = false }
        assertFalse(flow.confirm()); assertTrue(flow.error.isNotEmpty())
        port.succeeds = true
        assertTrue(flow.confirm()); assertEquals("", flow.error)
        assertFalse(flow.confirm()); assertEquals(2, port.writes)
    }
    @Test fun sessionReplacementAndAuthorityCallbackRevocationPreventDeletion() {
        val port = Port(); val old = BiometricDisableFlow(port)
        port.epoch++
        assertFalse(old.confirm()); assertEquals(0, port.writes)
        val closed = BiometricDisableFlow(port)
        port.duringAuthorization = { closed.close() }
        assertFalse(closed.confirm()); assertEquals(0, port.writes)
    }
    @Test fun storageExceptionIsRetryableAndRevokedWriteDoesNotComplete() {
        val port = Port(); val flow = BiometricDisableFlow(port)
        port.duringDisable = { error("unavailable") }
        assertFalse(flow.confirm()); assertFalse(flow.submitting); assertTrue(flow.error.isNotEmpty())
        port.succeeds = true; port.duringDisable = { port.epoch++ }
        assertFalse(flow.confirm()); assertEquals(2, port.writes)
    }
    @Test fun authorizationAndStorageCannotReenterConfirmation() {
        val port = Port(); val flow = BiometricDisableFlow(port)
        port.succeeds = true
        port.duringAuthorization = { assertFalse(flow.confirm()) }
        port.duringDisable = { assertFalse(flow.confirm()) }
        assertTrue(flow.confirm()); assertEquals(1, port.writes)
    }
}
