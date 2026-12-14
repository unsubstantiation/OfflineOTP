package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AuthenticationPasswordPolicyTest {
    @Test fun presentationUsesAuthenticationBaselineAndBackupStillAllowsClearing() {
        assertFalse(AuthenticationPasswordPolicy.valid("", ""))
        assertTrue(BackupPasswordPolicy.valid("", ""))
        val short = "x".repeat(PortableInputBounds.MIN_PASSWORD_CHARS - 1)
        assertFalse(AuthenticationPasswordPolicy.valid(short, short))
        val minimum = "x".repeat(PortableInputBounds.MIN_PASSWORD_CHARS)
        assertTrue(AuthenticationPasswordPolicy.valid(minimum, minimum))
        val maximum = "x".repeat(PortableInputBounds.MAX_TEXT_CHARS)
        assertTrue(AuthenticationPasswordPolicy.valid(maximum, maximum))
        assertFalse(AuthenticationPasswordPolicy.valid(maximum + "x", maximum + "x"))
        assertFalse(AuthenticationPasswordPolicy.valid(minimum, minimum + "x"))
    }
}
