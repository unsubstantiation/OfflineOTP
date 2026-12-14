package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AuthenticationPasswordEntryTest {
    private class Port : AuthenticationPasswordEntryPort {
        var epoch = 1L
        var active = true
        var duringAuthorization: () -> Unit = {}
        override fun generation() = epoch
        override fun authorized(): Boolean { duringAuthorization(); return active }
    }
    @Test fun invalidPairCanBeCorrectedAndAdmissionIsSingleUse() {
        val entry = AuthenticationPasswordEntry(Port())
        assertFalse(entry.admit("", "")); assertFalse(entry.admit("password", "different"))
        assertTrue(entry.admit("password", "password")); assertFalse(entry.admit("password", "password"))
    }
    @Test fun sessionReplacementAndDismissalRevokeAdmission() {
        val port = Port(); val old = AuthenticationPasswordEntry(port)
        port.epoch++; assertFalse(old.admit("password", "password"))
        val closed = AuthenticationPasswordEntry(port); closed.close()
        assertFalse(closed.admit("password", "password"))
    }
    @Test fun authorizationCannotReenterOrAdmitAfterRevocation() {
        val port = Port(); val entry = AuthenticationPasswordEntry(port)
        port.duringAuthorization = { assertFalse(entry.admit("password", "password")); entry.close() }
        assertFalse(entry.admit("password", "password"))
    }
}
