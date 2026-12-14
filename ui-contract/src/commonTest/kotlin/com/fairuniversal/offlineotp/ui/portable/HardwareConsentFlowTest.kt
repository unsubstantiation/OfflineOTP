package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class HardwareConsentFlowTest {
    private class Port : HardwareConsentPort {
        var epoch = 1L
        var revision = 1L
        var unlocked = true
        var passwordAuth = true
        var passwordCipher = true
        var duringAuthorization: () -> Unit = {}
        override fun generation() = epoch
        override fun accountRevision() = revision
        override fun authorized(): Boolean { duringAuthorization(); return unlocked }
        override fun passwordAuthentication() = passwordAuth
        override fun passwordEncryption() = passwordCipher
    }
    @Test fun enrollmentRequiresBothPasswordCapabilitiesAndRechecksThemAtConsent() {
        for (auth in listOf(false, true)) for (cipher in listOf(false, true)) {
            val port = Port().apply { passwordAuth = auth; passwordCipher = cipher }
            val flow = HardwareConsentFlow(HardwareConsentKind.ENROLL_UNLOCK, port)
            assertEquals(auth && cipher, flow.available)
            assertEquals(auth && cipher, flow.confirm())
            assertFalse(flow.confirm())
        }
        val port = Port()
        val flow = HardwareConsentFlow(HardwareConsentKind.ENROLL_UNLOCK, port)
        port.passwordCipher = false
        assertFalse(flow.confirm())
    }
    @Test fun counterConsentIsBoundToTheDisplayedAccountRevision() {
        val port = Port()
        val flow = HardwareConsentFlow(HardwareConsentKind.ADVANCE_COUNTER, port)
        port.revision++
        assertFalse(flow.confirm())
    }
    @Test fun everyConsentIsRevocableSessionBoundAndSingleUse() {
        for (kind in HardwareConsentKind.entries) {
            val port = Port()
            val old = HardwareConsentFlow(kind, port)
            port.epoch++
            assertFalse(old.confirm())
            val locked = HardwareConsentFlow(kind, port)
            port.unlocked = false
            assertFalse(locked.confirm())
            port.unlocked = true
            val closed = HardwareConsentFlow(kind, port)
            closed.close()
            assertFalse(closed.confirm())
            val accepted = HardwareConsentFlow(kind, port)
            assertTrue(accepted.confirm())
            assertFalse(accepted.confirm())
        }
    }
    @Test fun authorizationCannotReenterOrCloseAndStillAdmitAnEffect() {
        val port = Port()
        val flow = HardwareConsentFlow(HardwareConsentKind.REMOVE_UNLOCK, port)
        port.duringAuthorization = { assertFalse(flow.confirm()); flow.close() }
        assertFalse(flow.confirm())
    }
}
