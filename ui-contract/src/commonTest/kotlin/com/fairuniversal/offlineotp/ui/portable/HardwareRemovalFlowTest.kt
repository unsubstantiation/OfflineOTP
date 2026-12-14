package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class HardwareRemovalFlowTest {
    @Test fun explicitConsentIsSingleUseAndOnlyCompletionSelectsTerminalPhase() {
        for (success in listOf(false, true)) {
            val flow = HardwareRemovalFlow(4)
            assertEquals(PortableHardwareRemovalPhase.CONFIRM, flow.phase)
            assertFalse(flow.complete(true, 4, true))
            assertFalse(flow.beginSnapshot(4, false))
            assertTrue(flow.beginSnapshot(4, true))
            assertFalse(flow.beginSnapshot(4, true))
            assertEquals(PortableHardwareRemovalPhase.REMOVING, flow.phase)
            assertTrue(flow.complete(success, 4, true))
            assertEquals(if (success) PortableHardwareRemovalPhase.REMOVED else PortableHardwareRemovalPhase.FAILED, flow.phase)
            val words = VaultHardwareStrings()
            assertEquals(if (success) words.removeDone else words.removeRecordFailed, flow.message(words))
            assertFalse(flow.complete(!success, 4, true))
            assertFalse(flow.beginSnapshot(4, true))
        }
    }
    @Test fun revokedAuthorityOrClosedRequestsCannotPublishSuccess() {
        val stale = HardwareRemovalFlow(4)
        assertFalse(stale.beginSnapshot(5, true))
        for (close in listOf(false, true)) {
            val flow = HardwareRemovalFlow(4)
            assertTrue(flow.beginSnapshot(4, true))
            if (close) flow.close()
            assertFalse(flow.complete(true, 5, true))
            assertFalse(flow.complete(true, 4, true))
        }
        val denied = HardwareRemovalFlow(4)
        assertTrue(denied.beginSnapshot(4, true))
        assertFalse(denied.complete(true, 4, false))
    }
    @Test fun callbackCannotReenterOrCloseAndStillAdmitRemoval() {
        val flow = HardwareRemovalFlow(4)
        assertFalse(flow.begin({ 4 }) {
            assertFalse(flow.beginSnapshot(4, true))
            flow.close()
            true
        })
        assertEquals(PortableHardwareRemovalPhase.CONFIRM, flow.phase)
    }
}
