package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class UsageStampTest {
    @Test fun stampsAreMillisecondsSinceTheEpochAndNeverNegative() {
        assertTrue(UsageStamp.isValidStamp(0L))
        assertTrue(UsageStamp.isValidStamp(System.currentTimeMillis()))
        assertFalse(UsageStamp.isValidStamp(-1L))
    }

    @Test fun frequencyAdvancesByOne() {
        assertEquals(1L, UsageStamp.nextFrequency(0L))
        assertEquals(42L, UsageStamp.nextFrequency(41L))
    }

    @Test fun anImpossibleCounterRefusesTheWholeStamp() {
        assertNull(UsageStamp.nextFrequency(Long.MAX_VALUE))
        assertNull(UsageStamp.nextFrequency(-1L))
    }
}
