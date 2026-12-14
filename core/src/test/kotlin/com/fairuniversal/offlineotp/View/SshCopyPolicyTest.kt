package com.fairuniversal.offlineotp.View

import org.junit.Assert.assertEquals
import org.junit.Test

class SshCopyPolicyTest {
    @Test fun chooserOffersOnlyAvailableFieldsInStableOrder() {
        assertEquals(emptyList<SshCopyField>(), SshCopyPolicy.fields(false, false, false))
        assertEquals(listOf(SshCopyField.PUBLIC_KEY, SshCopyField.PASSWORD),
            SshCopyPolicy.fields(hasPublicKey = true, hasPrivateKey = false, hasPassword = true))
        assertEquals(SshCopyField.values().toList(), SshCopyPolicy.fields(true, true, true))
    }

    @Test fun selectorReturnsItsTypedFieldRatherThanAnIntegerOrDisplayLabel() {
        assertEquals("public", SshCopyPolicy.value(SshCopyField.PUBLIC_KEY, "public", "private", "password"))
        assertEquals("private", SshCopyPolicy.value(SshCopyField.PRIVATE_KEY, "public", "private", "password"))
        assertEquals("password", SshCopyPolicy.value(SshCopyField.PASSWORD, "public", "private", "password"))
    }
}
