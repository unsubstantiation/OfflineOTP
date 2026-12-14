package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.BackupPasswordFlow
import com.fairuniversal.offlineotp.ui.portable.BackupPasswordPort
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BackupPasswordFormTest {
    private class Port : BackupPasswordPort {
        var epoch = 1L
        var succeeds = false
        var writes = 0
        override fun generation() = epoch
        override fun authorized() = true
        override fun save(value: String): Boolean { writes++; return succeeds }
    }
    @Test fun failedWriteRetainsExactInputForRetryAndSuccessClearsIt() {
        val port = Port(); val form = BackupPasswordForm(BackupPasswordFlow(port))
        form.input.changePassword(" exact input ")
        form.input.changeConfirmation(" exact input ")
        form.input.toggleVisibility()
        assertFalse(form.confirm())
        assertEquals(" exact input ", form.input.password)
        assertEquals(" exact input ", form.input.confirmation)
        assertTrue(form.input.revealed)
        assertTrue(form.flow.error.isNotEmpty())
        port.succeeds = true
        assertTrue(form.confirm())
        assertTrue(form.input.closed)
        assertEquals("", form.input.password); assertEquals("", form.input.confirmation)
        assertFalse(form.input.revealed)
        assertFalse(form.confirm()); assertEquals(2, port.writes)
    }
    @Test fun dismissalClearsBothFieldsAndRevokesAnAlreadyValidForm() {
        val port = Port(); val form = BackupPasswordForm(BackupPasswordFlow(port))
        form.input.changePassword("secret"); form.input.changeConfirmation("secret")
        form.close(); port.succeeds = true
        assertEquals("", form.input.password); assertEquals("", form.input.confirmation)
        assertTrue(form.input.closed)
        assertFalse(form.confirm()); assertEquals(0, port.writes)
    }
    @Test fun blankPairClearsAndInvalidPairNeverWrites() {
        val port = Port().also { it.succeeds = true }
        val blank = BackupPasswordForm(BackupPasswordFlow(port))
        assertTrue(blank.confirm()); assertEquals(1, port.writes)
        val invalid = BackupPasswordForm(BackupPasswordFlow(port))
        invalid.input.changePassword("one"); invalid.input.changeConfirmation("two")
        assertFalse(invalid.confirm()); assertEquals(1, port.writes)
    }
}
