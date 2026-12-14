package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BackupPasswordFlowTest {
    private class Port : BackupPasswordPort {
        var epoch = 1L
        var active = true
        var succeeds = false
        var writes = 0
        var duringWrite: () -> Unit = {}
        var duringAuthorization: () -> Unit = {}
        override fun generation() = epoch
        override fun authorized(): Boolean { duringAuthorization(); return active }
        override fun save(value: String): Boolean { writes++; duringWrite(); return succeeds }
    }
    @Test fun policyAllowsClearButRejectsMismatchOversizeAndMalformedUnicode() {
        assertTrue(BackupPasswordPolicy.valid("", ""))
        assertTrue(BackupPasswordPolicy.valid(" a ", " a "))
        assertFalse(BackupPasswordPolicy.valid("a", "b"))
        val long = "x".repeat(PortableInputBounds.MAX_TEXT_CHARS + 1)
        assertFalse(BackupPasswordPolicy.valid(long, long))
        assertFalse(BackupPasswordPolicy.valid("\uD800", "\uD800"))
    }
    @Test fun failedSaveCanRetryAndSuccessIsSingleUse() {
        val port = Port(); val flow = BackupPasswordFlow(port)
        assertFalse(flow.submit("", "")); assertTrue(flow.error.isNotEmpty())
        port.succeeds = true
        assertTrue(flow.submit("", "")); assertEquals("", flow.error)
        assertFalse(flow.submit("", "")); assertEquals(2, port.writes)
    }
    @Test fun invalidInputAndRevokedSessionNeverWrite() {
        val port = Port(); val flow = BackupPasswordFlow(port)
        assertFalse(flow.submit("a", "b")); assertEquals(0, port.writes)
        port.epoch++
        assertFalse(flow.submit("", "")); assertEquals(0, port.writes)
    }
    @Test fun dismissalRevokesAndPostWriteRevocationDoesNotComplete() {
        val port = Port(); val flow = BackupPasswordFlow(port)
        flow.close(); assertFalse(flow.submit("", "")); assertEquals(0, port.writes)
        val other = BackupPasswordFlow(port)
        port.succeeds = true; port.duringWrite = { port.epoch++ }
        assertFalse(other.submit("", "")); assertEquals(1, port.writes)
    }
    @Test fun authorityAndStorageCallbacksCannotReenter() {
        val port = Port(); val flow = BackupPasswordFlow(port)
        port.succeeds = true
        port.duringAuthorization = { assertFalse(flow.submit("", "")) }
        port.duringWrite = { assertFalse(flow.submit("", "")) }
        assertTrue(flow.submit("", "")); assertEquals(1, port.writes)
    }
    @Test fun authorityCallbackRevocationIsCheckedBeforeWriting() {
        val port = Port(); val flow = BackupPasswordFlow(port)
        port.duringAuthorization = { flow.close() }
        assertFalse(flow.submit("", "")); assertEquals(0, port.writes)
        val other = BackupPasswordFlow(port)
        port.duringAuthorization = { port.epoch++ }
        assertFalse(other.submit("", "")); assertEquals(0, port.writes)
    }
    @Test fun storageExceptionIsRetryable() {
        val port = Port(); val flow = BackupPasswordFlow(port)
        port.duringWrite = { error("storage unavailable") }
        assertFalse(flow.submit("", "")); assertFalse(flow.submitting)
        assertTrue(flow.error.isNotEmpty())
        port.duringWrite = {}; port.succeeds = true
        assertTrue(flow.submit("", ""))
    }
}
