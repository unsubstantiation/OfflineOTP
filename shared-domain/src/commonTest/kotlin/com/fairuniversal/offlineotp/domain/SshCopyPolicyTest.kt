package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class SshCopyPolicyTest {
    @Test fun chooserOffersOnlyAvailableFieldsInStableOrder() {
        assertEquals(emptyList(), SshCopyPolicy.fields(false, false, false))
        assertEquals(listOf(SshCopyField.PUBLIC_KEY, SshCopyField.PASSWORD),
            SshCopyPolicy.fields(hasPublicKey = true, hasPrivateKey = false, hasPassword = true))
        assertEquals(SshCopyField.entries.toList(), SshCopyPolicy.fields(true, true, true))
    }

    @Test fun presenceIsNonEmptyNeverTrimmed() {
        assertEquals(listOf(SshCopyField.PUBLIC_KEY), SshCopyPolicy.fields(" ", "", ""))
        assertEquals(listOf(SshCopyField.PUBLIC_KEY, SshCopyField.PRIVATE_KEY, SshCopyField.PASSWORD),
            SshCopyPolicy.fields("pub", "priv", "pw"))
        assertEquals(emptyList(), SshCopyPolicy.fields("", "", ""))
    }

    @Test fun selectorReturnsItsTypedFieldRatherThanAnIntegerOrDisplayLabel() {
        assertEquals("public", SshCopyPolicy.value(SshCopyField.PUBLIC_KEY, "public", "private", "password"))
        assertEquals("private", SshCopyPolicy.value(SshCopyField.PRIVATE_KEY, "public", "private", "password"))
        assertEquals("password", SshCopyPolicy.value(SshCopyField.PASSWORD, "public", "private", "password"))
    }
}
