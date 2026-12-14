package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class FileImportPreviewFlowTest {
    private class Port : RestorePreviewAuthority {
        var epoch = 4L
        var allowed = true
        override fun generation() = epoch
        override fun authorized() = allowed
    }
    @Test fun selectionIsValidatedBeforeSingleUseInstallAdmission() {
        val port = Port()
        val flow = FileImportPreviewFlow(4)
        val ticket = flow.beginRead(port)
        assertTrue(ticket != 0L)
        assertTrue(flow.busy)
        assertEquals(0L, flow.beginRead(port))
        assertTrue(flow.decoded(ticket, port, 3))
        assertEquals(3, flow.count)
        assertNull(flow.beginInstall(port, emptySet()))
        assertNull(flow.beginInstall(port, setOf(-1, 3)))
        assertEquals(listOf(0, 2), flow.beginInstall(port, setOf(2, 0)))
        assertNull(flow.beginInstall(port, null))
        assertTrue(flow.complete(port, true))
        assertFalse(flow.complete(port, true))
        assertEquals(0L, flow.beginRead(port))
    }
    @Test fun emptyGenericDocumentIsNotAReadFailure() {
        val port = Port()
        val flow = FileImportPreviewFlow(4)
        assertTrue(flow.decoded(flow.beginRead(port), port, 0))
        assertEquals(emptyList(), flow.beginInstall(port, null))
        assertTrue(flow.complete(port, true))
    }
    @Test fun failedInstallAndReadCanRetryWithoutReusingTickets() {
        val port = Port()
        val flow = FileImportPreviewFlow(4)
        val old = flow.beginRead(port)
        assertFalse(flow.decoded(old, port, null))
        assertTrue(flow.failed)
        val next = flow.beginRead(port)
        assertFalse(flow.decoded(old, port, 2))
        assertTrue(flow.decoded(next, port, 2))
        assertNotNull(flow.beginInstall(port, null))
        assertTrue(flow.complete(port, false))
        assertTrue(flow.failed)
        assertTrue(flow.beginRead(port) != 0L)
    }
    @Test fun onlyAnExplicitlyRetainedPreviewCanRetrySelectionAfterFailedStorage() {
        val port = Port()
        val flow = FileImportPreviewFlow(4)
        assertTrue(flow.decoded(flow.beginRead(port), port, 3))
        assertEquals(listOf(1), flow.beginInstall(port, setOf(1)))
        assertTrue(flow.complete(port, false, previewRetained = true))
        assertTrue(flow.failed)
        assertEquals(3, flow.count)
        assertFalse(flow.complete(port, true, previewRetained = true))
        assertEquals(0L, flow.beginRead(port))
        assertEquals(listOf(0, 2), flow.beginInstall(port, setOf(2, 0)))
        assertFalse(flow.failed)
        assertTrue(flow.complete(port, true, previewRetained = true))
        assertNull(flow.count)
        assertNull(flow.beginInstall(port, setOf(0)))
    }
    @Test fun retainedPreviewCannotRetryAfterAuthorityRevocationOrClose() {
        for (revoke in listOf(true, false)) {
            val port = Port()
            val flow = FileImportPreviewFlow(4)
            assertTrue(flow.decoded(flow.beginRead(port), port, 2))
            assertNotNull(flow.beginInstall(port, setOf(0)))
            if (revoke) port.epoch++ else flow.close()
            assertFalse(flow.complete(port, false, previewRetained = true))
            assertNull(flow.count)
            assertNull(flow.beginInstall(port, setOf(0)))
        }
    }
    @Test fun revokedDecodeAndLateCompletionCannotPublish() {
        val port = Port()
        val flow = FileImportPreviewFlow(4)
        val ticket = flow.beginRead(port)
        port.epoch++
        assertFalse(flow.decoded(ticket, port, 2))
        assertTrue(flow.revoked)
        val next = FileImportPreviewFlow(port.epoch)
        assertTrue(next.decoded(next.beginRead(port), port, 1))
        assertNotNull(next.beginInstall(port, null))
        port.allowed = false
        assertFalse(next.complete(port, true))
        assertTrue(next.revoked)
    }
    @Test fun authorityCallbackCannotReenterOrReviveClosedFlow() {
        val flow = FileImportPreviewFlow(4)
        val port = object : RestorePreviewAuthority {
            override fun generation() = 4L
            override fun authorized(): Boolean {
                assertEquals(0L, flow.beginRead(this))
                flow.close()
                return true
            }
        }
        assertEquals(0L, flow.beginRead(port))
        assertTrue(flow.revoked)
    }
}
