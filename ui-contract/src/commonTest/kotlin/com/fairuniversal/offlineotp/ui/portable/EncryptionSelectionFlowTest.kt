package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EncryptionSelectionFlowTest {
    private class Port : EncryptionSelectionPort {
        var epoch = 1L
        var active = true
        var encryption = VaultEncryptionMethod.KEYSTORE
        var portable = false
        var passwordAuth = true
        var password = true
        var duringAuthorization: () -> Unit = {}
        var duringPasswordRead: () -> Unit = {}
        var catalog: Map<VaultEncryptionMethod, String>? = VaultEncryptionMethod.entries.reversed().associateWith { it.name }
        override fun generation() = epoch
        override fun authorized(): Boolean { duringAuthorization(); return active }
        override fun current() = encryption
        override fun portableVault() = portable
        override fun passwordAuthentication() = passwordAuth
        override fun hasPassword(): Boolean { duringPasswordRead(); return password }
        override fun labels() = catalog
    }
    @Test fun warningConsentIsSeparateAndSingleUse() {
        val flow = EncryptionSelectionFlow(Port())
        assertEquals(listOf("KEYSTORE", "PASSWORD"), flow.items)
        assertNull(flow.confirm())
        assertNull(flow.submit(1)); assertEquals(EncryptionSelectionStage.CONFIRM, flow.stage)
        assertNull(flow.submit(0))
        assertEquals(EncryptionSelectionAction.AUTHENTICATE_PASSWORD, flow.confirm())
        assertNull(flow.confirm())
    }
    @Test fun unchangedDoesNotAskForAuthenticationOrStartEncryption() {
        val flow = EncryptionSelectionFlow(Port())
        assertEquals(EncryptionSelectionAction.UNCHANGED, flow.submit(0))
        assertNull(flow.confirm())
    }
    @Test fun portableVaultNeverOffersDeviceOnlyEncryptionAndRechecksAtConsent() {
        val port = Port().also { it.encryption = VaultEncryptionMethod.PASSWORD; it.portable = true }
        val flow = EncryptionSelectionFlow(port)
        assertEquals(setOf(1), flow.enabledIndices); assertTrue(flow.introduction.isNotEmpty())
        assertNull(flow.submit(0))
        port.portable = false
        val changing = EncryptionSelectionFlow(port)
        assertNull(changing.submit(0)); port.portable = true
        assertNull(changing.confirm()); assertTrue(changing.error.isNotEmpty())
    }
    @Test fun prerequisitesRemainCorrectableAndAreRecheckedAtConsent() {
        val port = Port().also { it.passwordAuth = false }; val flow = EncryptionSelectionFlow(port)
        assertNull(flow.submit(1)); assertEquals(EncryptionSelectionStage.CHOOSE, flow.stage)
        assertTrue(flow.error.isNotEmpty())
        port.passwordAuth = true; port.password = false
        assertNull(flow.submit(1)); assertTrue(flow.error.isNotEmpty())
        port.password = true; assertNull(flow.submit(1))
        port.password = false; assertNull(flow.confirm()); assertTrue(flow.error.isNotEmpty())
        port.password = true
        assertEquals(EncryptionSelectionAction.AUTHENTICATE_PASSWORD, flow.confirm())
    }
    @Test fun replacementAndDismissalRevokePendingConsent() {
        val port = Port(); val flow = EncryptionSelectionFlow(port)
        flow.submit(1); port.epoch++
        assertNull(flow.confirm())
        val closed = EncryptionSelectionFlow(port); closed.submit(1); closed.close()
        assertNull(closed.confirm())
        val changed = EncryptionSelectionFlow(port); changed.submit(1)
        port.encryption = VaultEncryptionMethod.PASSWORD
        assertNull(changed.confirm())
    }
    @Test fun callbacksCannotReenterOrHandoffAfterRevocation() {
        val port = Port(); val flow = EncryptionSelectionFlow(port)
        port.duringAuthorization = { assertNull(flow.submit(0)); assertNull(flow.confirm()) }
        port.duringPasswordRead = { flow.close() }
        assertNull(flow.submit(1)); assertFalse(flow.submitting)
        assertEquals(EncryptionSelectionStage.CHOOSE, flow.stage)
    }
    @Test fun malformedCatalogFailsClosed() {
        val port = Port().also { it.catalog = mapOf(VaultEncryptionMethod.PASSWORD to "Password") }
        val flow = EncryptionSelectionFlow(port)
        assertFalse(flow.available); assertNull(flow.submit(1)); assertNull(flow.confirm())
    }
}
