package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class VaultMutationAdmissionTest {
    @Test fun quarantineLastsForTheLifeOfTheOwner() {
        val admission = VaultMutationAdmission()
        assertFalse(admission.blocked)
        admission.quarantine()
        assertTrue(admission.blocked)
        admission.quarantine()
        assertTrue(admission.blocked)
        assertEquals("VaultMutationAdmission(redacted)", admission.toString())
    }
}
