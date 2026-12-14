package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class PreferencesImportAdmissionTest {
    private class Port : PreferencesImportAuthority {
        var epoch = 3L
        var allowed = true
        override fun generation() = epoch
        override fun authorized() = allowed
    }
    @Test fun failedApplyRetainsPreviewButEveryApplyIsSingleUseInFlight() {
        val port = Port()
        val flow = PreferencesImportAdmission(3)
        assertFalse(flow.beginApply(port))
        val ticket = flow.beginRead(port)
        assertTrue(ticket != 0L)
        assertTrue(flow.busy)
        assertEquals(0L, flow.beginRead(port))
        val summary = PreferencesImportSummary(2, 1, false)
        assertTrue(flow.decoded(ticket, port, summary, PreferencesImportFailure.INVALID))
        assertTrue(flow.beginApply(port))
        assertFalse(flow.beginApply(port))
        assertTrue(flow.complete(port, false, PreferencesImportFailure.INVALID))
        assertSame(summary, flow.preview)
        assertEquals(PreferencesImportFailure.INVALID, flow.failure)
        assertTrue(flow.beginApply(port))
        assertTrue(flow.complete(port, true, PreferencesImportFailure.INVALID))
        assertNull(flow.preview)
        assertFalse(flow.beginApply(port))
        assertFalse(flow.complete(port, true, PreferencesImportFailure.INVALID))
    }
    @Test fun staleReadAndStalePostCommitCannotPublishPreviewOrCompletion() {
        val port = Port()
        val flow = PreferencesImportAdmission(3)
        val ticket = flow.beginRead(port)
        port.epoch++
        assertFalse(flow.decoded(ticket, port, PreferencesImportSummary(1, 0, false), PreferencesImportFailure.INVALID))
        assertTrue(flow.revoked)
        val next = PreferencesImportAdmission(4)
        assertTrue(next.decoded(next.beginRead(port), port, PreferencesImportSummary(1, 0, false), PreferencesImportFailure.INVALID))
        assertTrue(next.beginApply(port))
        port.allowed = false
        assertFalse(next.complete(port, true, PreferencesImportFailure.INVALID))
        assertTrue(next.revoked)
        assertNull(next.preview)
    }
    @Test fun authorityCannotReenterOrReviveAClosedPreview() {
        val flow = PreferencesImportAdmission(3)
        val port = object : PreferencesImportAuthority {
            override fun generation() = 3L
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
