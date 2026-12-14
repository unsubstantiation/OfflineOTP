package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class PreferencesImportFlowTest {
    private class Port : PreferencesImportPort {
        var epoch = 1L
        var writes = 0
        var fails = false
        var duringApply: () -> Unit = {}
        var appliedBytes: ByteArray? = null
        override fun generation() = epoch
        override fun authorized() = true
        override fun preview(bytes: ByteArray) = PreferencesImportSummary(2, 1, true)
        override fun apply(bytes: ByteArray): PreferencesImportSummary {
            writes++; appliedBytes = bytes; duringApply()
            if (fails) error("storage")
            return PreferencesImportSummary(2, 1, true)
        }
    }
    @Test fun previewNeverWritesAndApplyIsSingleUseWithBothBuffersCleared() {
        val port = Port(); val bytes = byteArrayOf(1); val flow = PreferencesImportFlow(port, bytes)
        assertTrue(flow.readPreview()); assertEquals(0, port.writes)
        assertNotNull(flow.confirm()); assertEquals(1, port.writes)
        assertTrue(bytes.all { it == 0.toByte() }); assertTrue(port.appliedBytes!!.all { it == 0.toByte() })
        assertNull(flow.confirm())
    }
    @Test fun failedApplyCanRetryWithoutLeakingItsDetachedBuffer() {
        val port = Port(); val bytes = byteArrayOf(1); val flow = PreferencesImportFlow(port, bytes)
        flow.readPreview(); port.fails = true
        assertNull(flow.confirm()); assertNotNull(flow.failure); assertEquals(1, bytes[0].toInt())
        assertTrue(port.appliedBytes!!.all { it == 0.toByte() })
        port.fails = false; assertNotNull(flow.confirm()); assertEquals(2, port.writes)
    }
    @Test fun revokedSessionAndDismissalClearBytesWithoutWriting() {
        val port = Port(); val bytes = byteArrayOf(1); val flow = PreferencesImportFlow(port, bytes)
        flow.readPreview(); port.epoch++; assertNull(flow.confirm())
        assertEquals(0, port.writes); assertEquals(0, bytes[0].toInt())
        val canceledBytes = byteArrayOf(2); val canceled = PreferencesImportFlow(port, canceledBytes)
        canceled.readPreview(); canceled.close(); assertNull(canceled.confirm())
        assertEquals(0, canceledBytes[0].toInt())
    }
    @Test fun applyCallbacksCannotReenterAndRevocationSuppressesCompletion() {
        val port = Port(); val bytes = byteArrayOf(1); val flow = PreferencesImportFlow(port, bytes)
        flow.readPreview(); port.duringApply = { assertNull(flow.confirm()); flow.close() }
        assertNull(flow.confirm()); assertEquals(1, port.writes)
        assertEquals(0, bytes[0].toInt()); assertEquals(0, port.appliedBytes!![0].toInt())
    }
}
