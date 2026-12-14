package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SearchFieldsFlowTest {
    private class Port : SearchFieldsPort {
        var epoch = 7L
        var active = true
        var succeeds = true
        val writes = mutableListOf<List<String>>()
        override fun generation() = epoch
        override fun authorized() = active
        override fun save(selection: List<String>): Boolean {
            writes.add(selection.toList())
            return succeeds
        }
    }

    @Test fun projectsTheCommonCatalogAndPersistsOnlyOnce() {
        val port = Port()
        val flow = SearchFieldsFlow(port, listOf("ISSUER"))
        assertEquals(listOf("choice:LABEL", "choice:ISSUER"), flow.state.sections.single().rows.map { it.key })
        assertEquals(setOf(1), flow.initialSelected)
        assertTrue(flow.confirmSelection(setOf(0)))
        assertEquals(listOf(listOf("LABEL")), port.writes)
        assertFalse(flow.confirmSelection(setOf(1)))
        assertEquals(1, port.writes.size)
    }

    @Test fun refusesEmptyAndInvalidIndicesWithoutWritingOrConsumingTheFlow() {
        val port = Port()
        val flow = SearchFieldsFlow(port, listOf("LABEL"))
        assertFalse(flow.confirmSelection(emptySet()))
        assertTrue(flow.state.message.isNotEmpty())
        assertFalse(flow.confirmSelection(setOf(-1, 0)))
        assertFalse(flow.confirmSelection(setOf(0, 2)))
        assertTrue(port.writes.isEmpty())
        assertTrue(flow.confirmSelection(setOf(1)))
    }

    @Test fun failedPersistenceRetainsSelectionAndAllowsRetry() {
        val port = Port().also { it.succeeds = false }
        val flow = SearchFieldsFlow(port, listOf("ISSUER"))
        assertFalse(flow.confirmSelection(setOf(0)))
        assertEquals(setOf(0), flow.initialSelected)
        assertTrue(flow.state.message.isNotEmpty())
        port.succeeds = true
        assertTrue(flow.confirmSelection(setOf(0)))
        assertEquals(listOf(listOf("LABEL"), listOf("LABEL")), port.writes)
    }

    @Test fun lockGenerationChangeAndDismissalRevokeTheOperation() {
        for (revoke in listOf<(Port, SearchFieldsFlow) -> Unit>(
            { port, _ -> port.active = false },
            { port, _ -> port.epoch++ },
            { _, flow -> flow.close() }
        )) {
            val port = Port()
            val flow = SearchFieldsFlow(port, listOf("LABEL"))
            revoke(port, flow)
            assertFalse(flow.confirmSelection(setOf(1)))
            assertTrue(port.writes.isEmpty())
        }
    }

    @Test fun lossOfAuthorityDuringPersistenceIsNotReportedAsSuccessfulCompletion() {
        var epoch = 7L
        val port = object : SearchFieldsPort {
            override fun generation() = epoch
            override fun authorized() = true
            override fun save(selection: List<String>): Boolean { epoch++; return true }
        }
        assertFalse(SearchFieldsFlow(port, listOf("LABEL")).confirmSelection(setOf(0)))
    }
}
