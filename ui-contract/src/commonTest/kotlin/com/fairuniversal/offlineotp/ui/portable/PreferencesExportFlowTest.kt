package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class PreferencesExportFlowTest {
    private class Port : PreferencesExportPort {
        var epoch = 1L
        var active = true
        var bytes = byteArrayOf(1, 2, 3)
        var writes = 0
        var succeeds = true
        var callback: () -> Unit = {}
        var duringAuthorization: () -> Unit = {}
        var duringPrepare: () -> Unit = {}
        var duringGeneration: () -> Unit = {}
        override fun generation(): Long { duringGeneration(); return epoch }
        override fun authorized(): Boolean { duringAuthorization(); return active }
        override fun prepare(includeSecrets: Boolean): PreferencesExportPayload {
            duringPrepare()
            return PreferencesExportPayload(bytes, 3, includeSecrets)
        }
        override fun write(destination: String, payload: PreferencesExportPayload, authorized: () -> Boolean): Boolean {
            writes++; callback(); return succeeds && authorized()
        }
    }
    @Test fun saveIsSingleUseAndAlwaysClearsBytes() {
        for (secrets in listOf(false, true)) {
            val port = Port(); val flow = PreferencesExportFlow(port)
            assertTrue(flow.prepare(secrets))
            assertEquals(if (secrets) PreferencesExportFeedback.SAVED_WITH_SECRETS else PreferencesExportFeedback.SAVED,
                flow.save("destination")?.feedback)
            assertTrue(port.bytes.all { it == 0.toByte() })
            assertNull(flow.save("destination")); assertEquals(1, port.writes)
        }
    }
    @Test fun staleSessionAndCancellationPreventWritesAndClearPayload() {
        val port = Port(); val flow = PreferencesExportFlow(port)
        flow.prepare(false); port.epoch++
        assertNull(flow.save("destination")); assertEquals(0, port.writes)
        assertTrue(port.bytes.all { it == 0.toByte() })
        port.bytes = byteArrayOf(4); flow.prepare(true); flow.clear()
        assertNull(flow.save("destination")); assertTrue(port.bytes.all { it == 0.toByte() })
    }
    @Test fun exceptionAndRevocationDuringWriteClearBytesAndSuppressStaleFeedback() {
        val port = Port(); val flow = PreferencesExportFlow(port)
        flow.prepare(false); port.callback = { error("write failed") }
        assertEquals(PreferencesExportFeedback.FAILED, flow.save("destination")?.feedback)
        assertTrue(port.bytes.all { it == 0.toByte() })
        port.bytes = byteArrayOf(5); flow.prepare(false); port.callback = { flow.clear() }
        assertNull(flow.save("destination")); assertTrue(port.bytes.all { it == 0.toByte() })
    }
    @Test fun writeCallbacksCannotReenterOrReplacePendingPayload() {
        val port = Port(); val flow = PreferencesExportFlow(port)
        flow.prepare(false)
        port.callback = { assertNull(flow.save("other")); assertFalse(flow.prepare(false)) }
        assertNotNull(flow.save("destination")); assertEquals(1, port.writes)
    }
    @Test fun postSerializationCapabilityExceptionClearsPreparedPayloadAndPermitsRetry() {
        val port = Port(); val flow = PreferencesExportFlow(port)
        port.duringPrepare = { port.duringAuthorization = { error("capability unavailable") } }
        assertFalse(flow.prepare(true))
        assertTrue(port.bytes.all { it == 0.toByte() }); assertEquals(0, port.writes)
        port.duringAuthorization = {}; port.duringPrepare = {}; port.bytes = byteArrayOf(7)
        assertTrue(flow.prepare(false)); assertNotNull(flow.save("destination"))
    }
    @Test fun capabilityExceptionDuringSaveClearsPayloadWithoutWritingOrFeedback() {
        val port = Port(); val flow = PreferencesExportFlow(port)
        assertTrue(flow.prepare(true))
        port.duringAuthorization = { error("capability unavailable") }
        assertNull(flow.save("destination"))
        assertTrue(port.bytes.all { it == 0.toByte() }); assertEquals(0, port.writes)
        assertNull(flow.completion)
    }
    @Test fun capabilityExceptionAfterWriteSuppressesFeedbackAndClearsPayload() {
        val port = Port(); val flow = PreferencesExportFlow(port)
        assertTrue(flow.prepare(false))
        port.callback = { port.duringAuthorization = { error("revoked capability") } }
        assertNull(flow.save("destination"))
        assertTrue(port.bytes.all { it == 0.toByte() }); assertEquals(1, port.writes)
        assertNull(flow.completion)
    }

    @Test fun generationCallbackRevocationAfterSerializationIsRecheckedBeforeRetention() {
        val port = Port(); val flow = PreferencesExportFlow(port)
        port.duringPrepare = { port.duringGeneration = { flow.clear() } }
        assertFalse(flow.prepare(true))
        assertTrue(port.bytes.all { it == 0.toByte() })
        assertNull(flow.save("destination")); assertEquals(0, port.writes)
    }

}
