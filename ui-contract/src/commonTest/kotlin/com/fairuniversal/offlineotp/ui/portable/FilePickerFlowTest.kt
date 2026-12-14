package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FilePickerFlowTest {
    private class Port : FilePickerAuthority {
        var epoch = 7L
        var allowed = true
        override fun generation() = epoch
        override fun authorized() = allowed
    }
    private val purpose = FilePickerPurpose.OPEN_ENCRYPTED_BACKUP
    @Test fun nestedPickerCannotReenterAndOneSelectionIsDeliveredOnce() {
        val flow = FilePickerFlow(Port())
        var delivered = 0
        assertTrue(flow.select(purpose, {
            assertFalse(flow.select<String>(purpose, { error("nested picker") }, { error("nested consumer") }, { error(it) }))
            "selected"
        }, { assertEquals("selected", it); delivered++ }, { error(it) }))
        assertEquals(1, delivered)
    }
    @Test fun staleClosedOrReplacedRequestDiscardsWithoutPublishing() {
        for (reason in 0..3) {
            val port = Port(); val flow = FilePickerFlow(port); var eligible = true; var discarded = 0
            assertFalse(flow.select(purpose, {
                when (reason) { 0 -> port.epoch++; 1 -> port.allowed = false; 2 -> flow.close(); else -> eligible = false }
                "handle"
            }, { error("stale consumer") }, { error("stale failure") }, discard = { discarded++ }, eligible = { eligible }))
            assertEquals(1, discarded)
        }
    }
    @Test fun cancellationDoesNotReportFailureAndAnotherSelectionCanStart() {
        val flow = FilePickerFlow(Port())
        assertFalse(flow.select<String>(purpose, { null }, { error("cancelled consumer") }, { error(it) }))
        assertTrue(flow.select(purpose, { "next" }, {}, { error(it) }))
    }
    @Test fun pickerAndConsumerFailuresAreDistinctAndNeitherRetries() {
        val words = FilePickerFailureStrings(backupSource = "picker", selectionFailed = "consumer")
        val flow = FilePickerFlow(Port()); val failures = mutableListOf<String>(); var calls = 0
        assertFalse(flow.select<String>(purpose, { calls++; error("private provider details") }, {}, { failures += it }, words))
        assertEquals(listOf("picker"), failures); assertEquals(1, calls)
        assertFalse(flow.select(purpose, { "file" }, { calls++; error("private consumer details") }, { failures += it }, words))
        assertEquals(listOf("picker", "consumer"), failures); assertEquals(2, calls)
    }
    @Test fun authorityLossSuppressesFailuresAndAdmissionCannotReviveClosedFlow() {
        val port = Port(); val flow = FilePickerFlow(port)
        assertFalse(flow.select<String>(purpose, { port.epoch++; error("provider") }, {}, { error(it) }))
        flow.close()
        assertFalse(flow.select<String>(purpose, { error("closed picker") }, {}, { error(it) }))
        lateinit var closing: FilePickerFlow
        closing = FilePickerFlow(object : FilePickerAuthority {
            override fun generation() = 7L
            override fun authorized(): Boolean { closing.close(); return true }
        })
        assertFalse(closing.select<String>(purpose, { error("closed during admission") }, {}, { error(it) }))
    }
}
