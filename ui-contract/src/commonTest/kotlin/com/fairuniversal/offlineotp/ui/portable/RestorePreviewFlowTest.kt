package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class RestorePreviewFlowTest {
    private class Authority : RestorePreviewAuthority {
        var epoch = 7L
        var allowed = true
        override fun generation() = epoch
        override fun authorized() = allowed
    }
    @Test fun confirmationRequiresDecodedPreviewAndIsSingleUse() {
        val port = Authority()
        val flow = RestorePreviewFlow(7)
        assertFalse(flow.beginInstall(port, false, 1))
        val ticket = flow.beginRead(port, "password", "auto")
        assertTrue(ticket != 0L)
        assertTrue(flow.busy)
        assertEquals(0L, flow.beginRead(port, "other", null))
        assertTrue(flow.decoded(ticket, port, 2, true))
        assertEquals(2, flow.count)
        assertFalse(flow.decoded(ticket, port, 2, true))
        assertTrue(flow.beginInstall(port, true, 3))
        assertTrue(flow.replace)
        assertFalse(flow.beginInstall(port, false, 3))
        assertTrue(flow.complete(port, true))
        assertFalse(flow.complete(port, true))
        assertEquals(0L, flow.beginDocumentRead(port))
    }
    @Test fun failedReadCanRetryButCannotDeliverAnOldTicket() {
        val port = Authority()
        val flow = RestorePreviewFlow(7)
        val old = flow.beginDocumentRead(port)
        assertFalse(flow.readFailed(old, port))
        assertTrue(flow.failed)
        val next = flow.beginDocumentRead(port)
        assertTrue(next != old)
        assertFalse(flow.decoded(old, port, 1, true))
        assertTrue(flow.busy)
        assertTrue(flow.decoded(next, port, 1, true))
    }
    @Test fun invalidDecodedResultsAndOversizePlanNeverInstall() {
        val port = Authority()
        for ((count, unique) in listOf(0 to true, 2001 to true, 2 to false)) {
            val flow = RestorePreviewFlow(7)
            val ticket = flow.beginDocumentRead(port)
            assertFalse(flow.decoded(ticket, port, count, unique))
            assertTrue(flow.failed)
            assertFalse(flow.beginInstall(port, false, 1))
        }
        val flow = RestorePreviewFlow(7)
        val ticket = flow.beginDocumentRead(port)
        assertTrue(flow.decoded(ticket, port, 1, true))
        assertFalse(flow.beginInstall(port, false, 2001))
        assertTrue(flow.failed)
    }
    @Test fun revokedSessionCannotAcceptDecodeOrReportCompletion() {
        val port = Authority()
        val flow = RestorePreviewFlow(7)
        val ticket = flow.beginDocumentRead(port)
        port.epoch++
        assertFalse(flow.decoded(ticket, port, 1, true))
        val second = RestorePreviewFlow(port.epoch)
        val next = second.beginDocumentRead(port)
        assertTrue(second.decoded(next, port, 1, true))
        assertTrue(second.beginInstall(port, false, 1))
        port.allowed = false
        assertFalse(second.complete(port, true))
    }
    @Test fun authorityCallbackCannotReenterOrResurrectClosedOwner() {
        val flow = RestorePreviewFlow(7)
        val port = object : RestorePreviewAuthority {
            override fun generation() = 7L
            override fun authorized(): Boolean {
                assertEquals(0L, flow.beginDocumentRead(this))
                flow.close()
                return true
            }
        }
        assertEquals(0L, flow.beginDocumentRead(port))
        assertEquals(0L, flow.beginRead(Authority(), "password", "auto"))
    }
}
