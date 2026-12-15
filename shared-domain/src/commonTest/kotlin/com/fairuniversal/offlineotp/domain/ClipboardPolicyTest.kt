package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class ClipboardPolicyTest {
    @Test fun theSecondsAndMillisFormsAreTheSameBound() {
        assertEquals(30_000L, ClipboardPolicy.EXPIRY_MILLIS)
        assertEquals(ClipboardPolicy.EXPIRY_MILLIS / 1000.0, ClipboardPolicy.EXPIRY_SECONDS)
    }
}
