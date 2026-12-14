package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AuthenticationSelectionFlowTest {
    private class Port : AuthenticationSelectionPort {
        var epoch = 1L
        var active = true
        var encryptedWithPassword = false
        var secure = true
        var catalog: Map<AuthenticationMethod, String>? = AuthenticationMethod.entries.reversed().associateWith { it.name }
        var duringAuthorization: () -> Unit = {}
        var duringDeviceCheck: () -> Unit = {}
        override fun generation() = epoch
        override fun authorized(): Boolean { duringAuthorization(); return active }
        override fun current() = AuthenticationMethod.PASSWORD
        override fun passwordEncryption() = encryptedWithPassword
        override fun deviceSecure(): Boolean { duringDeviceCheck(); return secure }
        override fun labels() = catalog
    }
    @Test fun semanticOrderAndHandoffsAreCommonAndSingleUse() {
        for ((index, action) in listOf(AuthenticationSelectionAction.DISABLE,
            AuthenticationSelectionAction.PASSWORD_ENTRY, AuthenticationSelectionAction.DEVICE).withIndex()) {
            val flow = AuthenticationSelectionFlow(Port())
            assertEquals(listOf("NONE", "PASSWORD", "DEVICE"), flow.items)
            assertEquals(1, flow.selectedIndex)
            assertEquals(action, flow.submit(index))
            assertNull(flow.submit(index))
        }
    }
    @Test fun passwordEncryptionRejectsNonPasswordButKeepsSelectionForCorrection() {
        val port = Port().also { it.encryptedWithPassword = true }
        val flow = AuthenticationSelectionFlow(port)
        assertNull(flow.submit(0)); assertTrue(flow.error.isNotEmpty()); assertEquals(0, flow.selectedIndex)
        assertNull(flow.submit(2)); assertTrue(flow.error.isNotEmpty())
        assertEquals(AuthenticationSelectionAction.PASSWORD_ENTRY, flow.submit(1))
        assertEquals("", flow.error)
    }
    @Test fun deviceReadinessIsRecheckedAndFailureCanRetry() {
        val port = Port().also { it.secure = false }; val flow = AuthenticationSelectionFlow(port)
        assertNull(flow.submit(2)); assertTrue(flow.error.isNotEmpty())
        port.secure = true
        assertEquals(AuthenticationSelectionAction.DEVICE, flow.submit(2))
    }
    @Test fun replacedSessionEncryptionAndDismissalRevokeHandoffs() {
        val port = Port(); val old = AuthenticationSelectionFlow(port)
        port.epoch++; assertNull(old.submit(1))
        val changed = AuthenticationSelectionFlow(port)
        port.encryptedWithPassword = true; assertNull(changed.submit(1))
        val dismissed = AuthenticationSelectionFlow(port)
        dismissed.close(); assertNull(dismissed.submit(1))
    }
    @Test fun authorityAndDeviceCallbacksCannotReenterOrCompleteAfterRevocation() {
        val port = Port(); val flow = AuthenticationSelectionFlow(port)
        port.duringAuthorization = { assertNull(flow.submit(0)) }
        port.duringDeviceCheck = { assertNull(flow.submit(0)); port.epoch++ }
        assertNull(flow.submit(2)); assertFalse(flow.submitting)
        val closed = AuthenticationSelectionFlow(port)
        port.duringAuthorization = { closed.close() }
        assertNull(closed.submit(1))
    }
    @Test fun malformedCatalogAndInvalidIndicesDoNotProduceActions() {
        val port = Port().also { it.catalog = mapOf(AuthenticationMethod.NONE to "None") }
        val invalid = AuthenticationSelectionFlow(port)
        assertFalse(invalid.available); assertNull(invalid.submit(0))
        val valid = AuthenticationSelectionFlow(Port())
        assertNull(valid.submit(-1)); assertNull(valid.submit(3))
        assertNotNull(valid.submit(1))
    }
}
