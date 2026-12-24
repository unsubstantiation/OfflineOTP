package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class VaultMutationAdmissionTest {
    @Test fun quarantineIsSharedByEveryOwnerUntilRecovery() {
        val admission = VaultMutationAdmission()
        assertFalse(admission.blocked)
        admission.quarantine()
        assertTrue(admission.blocked)
        admission.quarantine()
        assertTrue(admission.blocked)
        admission.recovered()
        assertFalse(admission.blocked)
        assertEquals("VaultMutationAdmission(redacted)", admission.toString())
    }
}
