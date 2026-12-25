package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BackupSourceFlowTest {
    private class Port : BackupSourcePort {
        var epoch = 1L
        var active = true
        var current = BackupPasswordSource.SEPARATE_PASSWORD
        var succeeds = true
        var writes = 0
        var duringWrite: () -> Unit = {}
        override fun generation() = epoch
        override fun authorized() = active
        override fun read() = current
        override fun save(source: BackupPasswordSource): Boolean {
            writes++
            duringWrite()
            if (!succeeds) return false
            current = source
            return true
        }
    }

    @Test fun everySourceStartsSelectedAndSavesOnce() {
        for (source in BackupPasswordSource.entries) {
            val port = Port().also { it.current = source }
            val flow = BackupSourceFlow(port)
            assertEquals(source.ordinal, flow.selectedIndex)
            val next = (source.ordinal + 1) % BackupPasswordSource.entries.size
            assertTrue(flow.submit(next)); assertEquals(BackupPasswordSource.entries[next], port.current)
            assertFalse(flow.submit(source.ordinal)); assertEquals(1, port.writes)
        }
    }

    @Test fun failureAndExceptionKeepTheChoiceForRetry() {
        for (throwing in listOf(false, true)) {
            val port = Port().also { it.succeeds = false }; val flow = BackupSourceFlow(port)
            if (throwing) port.duringWrite = { error("unavailable") }
            assertFalse(flow.submit(2))
            assertEquals(BackupSourceText.SAVE_FAILED.fallback, flow.error); assertEquals(2, flow.selectedIndex)
            assertFalse(flow.submitting); assertEquals(BackupPasswordSource.SEPARATE_PASSWORD, port.current)
            port.succeeds = true; port.duringWrite = {}
            assertTrue(flow.submit(2)); assertEquals("", flow.error)
            assertEquals(BackupPasswordSource.VAULT_COPY, port.current); assertEquals(2, port.writes)
        }
    }

    @Test fun invalidIndicesRevokedAuthorityAndClosedFormsCannotReachStorage() {
        val port = Port(); val flow = BackupSourceFlow(port)
        assertFalse(flow.submit(-1)); assertFalse(flow.submit(3))
        port.active = false; assertFalse(flow.submit(0)); port.active = true
        port.epoch++; assertFalse(flow.submit(0))
        val closed = BackupSourceFlow(port); closed.close(); assertFalse(closed.submit(0))
        assertEquals(0, port.writes)
    }

    @Test fun slowFailureAndReentrantStorageCannotCompleteARevokedForm() {
        val port = Port().also { it.succeeds = false }; val flow = BackupSourceFlow(port)
        port.duringWrite = { assertFalse(flow.submit(1)); flow.close() }
        assertFalse(flow.submit(2)); assertEquals(1, port.writes); assertEquals("", flow.error)
        assertFalse(flow.submitting)
    }
}
