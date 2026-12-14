package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.AuthenticationPasswordEntry
import com.fairuniversal.offlineotp.ui.portable.AuthenticationPasswordEntryPort
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AuthenticationPasswordFormTest {
    private class Port : AuthenticationPasswordEntryPort {
        var epoch = 1L
        override fun generation() = epoch
        override fun authorized() = true
    }
    @Test fun handoffClearsBeforeReturningAndIsSingleUse() {
        val form = AuthenticationPasswordForm(AuthenticationPasswordEntry(Port()))
        form.input.changePassword("password"); form.input.changeConfirmation("password")
        form.input.toggleVisibility()
        assertEquals("password", form.take())
        assertTrue(form.input.closed); assertFalse(form.input.revealed)
        assertEquals("", form.input.password); assertEquals("", form.input.confirmation)
        assertNull(form.take())
    }
    @Test fun cancellationClearsFieldsAndReplacementPreventsHandoff() {
        val port = Port(); val form = AuthenticationPasswordForm(AuthenticationPasswordEntry(port))
        form.input.changePassword("password"); form.input.changeConfirmation("password")
        port.epoch++; assertNull(form.take())
        form.close()
        assertEquals("", form.input.password); assertEquals("", form.input.confirmation)
        assertNull(form.take())
    }
}
