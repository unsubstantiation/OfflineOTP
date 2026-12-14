package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KeyStoreResetFlowTest {
    private class Port : KeyStoreResetPort {
        var epoch = 1L
        var active = true
        var special = true
        var method = VaultEncryptionMethod.PASSWORD
        var duringAuthorization: () -> Unit = {}
        override fun generation() = epoch
        override fun authorized(): Boolean { duringAuthorization(); return active }
        override fun specialFeaturesEnabled() = special
        override fun encryption() = method
    }
    @Test fun warningMatchesOpeningEncryptionAndConsentIsSingleUse() {
        for (method in VaultEncryptionMethod.entries) {
            val port = Port().also { it.method = method }
            val flow = KeyStoreResetFlow(port) { it.name }
            assertEquals(if (method == VaultEncryptionMethod.PASSWORD) "PASSWORD_WARNING" else "DEVICE_WARNING", flow.warning)
            assertTrue(flow.confirm()); assertFalse(flow.confirm())
        }
    }
    @Test fun optOutAndChangedEncryptionPreventResetConsent() {
        val port = Port().also { it.special = false }
        val unavailable = KeyStoreResetFlow(port)
        assertFalse(unavailable.available); port.special = true; assertFalse(unavailable.confirm())
        val optedOut = KeyStoreResetFlow(port); port.special = false
        assertFalse(optedOut.confirm()); assertTrue(optedOut.error.isNotEmpty())
        port.special = true
        val changed = KeyStoreResetFlow(port); port.method = VaultEncryptionMethod.KEYSTORE
        assertFalse(changed.confirm()); assertTrue(changed.error.isNotEmpty())
    }
    @Test fun sessionAndDismissalRevokeConsent() {
        val port = Port(); val old = KeyStoreResetFlow(port)
        port.epoch++; assertFalse(old.confirm())
        val closed = KeyStoreResetFlow(port); closed.close(); assertFalse(closed.confirm())
    }
    @Test fun callbackCannotReenterOrCompleteRevokedConsent() {
        val port = Port(); val flow = KeyStoreResetFlow(port)
        port.duringAuthorization = { assertFalse(flow.confirm()); flow.close() }
        assertFalse(flow.confirm()); assertFalse(flow.submitting)
    }
}
