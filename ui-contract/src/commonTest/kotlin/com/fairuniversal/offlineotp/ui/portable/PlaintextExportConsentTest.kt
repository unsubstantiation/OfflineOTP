package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class PlaintextExportConsentTest {
    private class Port : PlaintextExportHandoffPort {
        var epoch = 4L
        var version = 2L
        var allowed = true
        var prepared = true
        var handoffAccepted = true
        var preparations = 0
        var handoffs = 0
        var releases = 0
        var onPrepare: () -> Unit = {}
        override fun generation() = epoch
        override fun revision() = version
        override fun authorized() = allowed
        override fun prepare(): Boolean { preparations++; onPrepare(); return prepared }
        override fun handoff(): Boolean { handoffs++; return handoffAccepted }
        override fun release() { releases++ }
    }
    private fun consent() = PlaintextExportConsent(PlaintextExportKind.ARCHIVE, 4, 2)
    @Test fun acceptedNativeShareIsNotReportedAsASavedFileAndCannotReplay() {
        val consent = consent()
        val port = Port()
        val result = consent.execute(port)
        assertTrue(result.accepted)
        assertTrue(result.closeSurface)
        assertTrue(result.handedOff)
        assertNotEquals(PlaintextExportPhase.SAVED, consent.phase)
        assertFalse(consent.execute(port).accepted)
        assertEquals(1, port.preparations)
        assertEquals(1, port.handoffs)
        assertEquals(1, port.releases)
    }
    @Test fun changedSelectionOrSessionNeverPreparesOrHandsOff() {
        for (change in listOf<(Port) -> Unit>({ it.version++ }, { it.epoch++ }, { it.allowed = false })) {
            val port = Port().also(change)
            assertFalse(consent().execute(port).handedOff)
            assertEquals(0, port.preparations)
            assertEquals(0, port.handoffs)
            assertEquals(1, port.releases)
        }
    }
    @Test fun failedPreparationIsAcknowledgementOnlyNotAnotherExport() {
        val consent = consent()
        val port = Port().apply { prepared = false }
        assertFalse(consent.execute(port).closeSurface)
        assertEquals(PlaintextExportPhase.FAILED, consent.phase)
        assertTrue(consent.execute(port).closeSurface)
        assertEquals(1, port.preparations)
        assertEquals(0, port.handoffs)
    }
    @Test fun serializerCannotReenterOrChangeRevisionAndStillShare() {
        val consent = consent()
        val port = Port()
        port.onPrepare = { assertFalse(consent.execute(port).accepted); port.version++ }
        assertFalse(consent.execute(port).handedOff)
        assertEquals(0, port.handoffs)
        assertEquals(1, port.releases)
    }
}
