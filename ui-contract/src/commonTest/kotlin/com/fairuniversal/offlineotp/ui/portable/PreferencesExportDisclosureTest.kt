package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class PreferencesExportDisclosureTest {
    private class Port : PreferencesExportDisclosurePort {
        var epoch = 1L
        var active = true
        var capable = true
        var callback: () -> Unit = {}
        override fun generation() = epoch
        override fun authorized(): Boolean { callback(); return active }
        override fun canExportSavedPassword() = capable
    }
    @Test fun composesWarningsAndRequiresExplicitSingleUseOptIn() {
        val disclosure = PreferencesExportDisclosure(Port(), "Question", "Explanation")
        assertEquals("Question\n\nExplanation", disclosure.detail)
        assertEquals(false, disclosure.confirm(false)); assertNull(disclosure.confirm(true))
        assertEquals(true, PreferencesExportDisclosure(Port(), "", "").confirm(true))
    }
    @Test fun unavailableCapabilityNeverExportsSavedPasswordButAllowsPublicExport() {
        val port = Port().also { it.capable = false }
        val disclosure = PreferencesExportDisclosure(port, "", "")
        assertFalse(disclosure.allowBackupPassword)
        assertNull(disclosure.confirm(true)); assertEquals(false, disclosure.confirm(false))
    }
    @Test fun lostCapabilityDoesNotSilentlyDowngradeExplicitSecretRequest() {
        val port = Port(); val disclosure = PreferencesExportDisclosure(port, "", "")
        port.capable = false; assertNull(disclosure.confirm(true))
        assertEquals(false, disclosure.confirm(false))
    }
    @Test fun staleSessionDismissalAndReentrantAuthorityCannotConfirm() {
        val port = Port(); val old = PreferencesExportDisclosure(port, "", "")
        port.epoch++; assertNull(old.confirm(false))
        val closed = PreferencesExportDisclosure(port, "", ""); closed.close(); assertNull(closed.confirm(false))
        val live = PreferencesExportDisclosure(port, "", "")
        port.callback = { assertNull(live.confirm(false)); live.close() }
        assertNull(live.confirm(false))
    }
}
