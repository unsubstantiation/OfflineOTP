package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class OathOperationPolicyTest {
    private val policy = OathOperationPolicy()
    private val selected = OathCredentialIdentity("key-a", "raw-id", "alice", "issuer", 1, 30)

    @Test fun reconnectRequiresOneExactRawIdentity() {
        assertEquals(1, policy.uniqueMatch(selected, listOf(selected.copy(account = "other"), selected)), "exact match")
        for (other in listOf(selected.copy(deviceID = "key-b"), selected.copy(rawID = "other-id"),
            selected.copy(account = "bob"), selected.copy(issuer = null), selected.copy(issuer = ""),
            selected.copy(type = 2), selected.copy(period = 60), selected.copy(rawID = null))) {
            assertEquals(-1, policy.uniqueMatch(selected, listOf(other)), "different identity")
        }
        assertEquals(-1, policy.uniqueMatch(selected, listOf(selected, selected.copy())), "ambiguous")
        assertEquals(-1, policy.uniqueMatch(selected, emptyList()), "absent")
        assertEquals("OathCredentialIdentity(redacted)", selected.toString(), "no identity in logs")
    }

    @Test fun counterConsentCannotBeSubstitutedByTimeBasedAdmission() {
        assertFalse(policy.permitsCalculation(0, false))
        assertTrue(policy.permitsCalculation(0, true))
        assertTrue(policy.permitsCalculation(30, false))
        assertTrue(policy.permitsCalculation(86400, false))
        for (period in listOf(-1L, 86401L, Long.MAX_VALUE)) {
            assertFalse(policy.permitsCalculation(period, false))
            assertFalse(policy.permitsCalculation(period, true))
        }
    }

    @Test fun nativeTimePeriodsUseThePortableWholeSecondRange() {
        assertTrue(policy.validTimeBasedPeriod(1.0))
        assertTrue(policy.validTimeBasedPeriod(86400.0))
        for (period in listOf(0.0, 0.5, 30.5, 86401.0, Double.NaN,
            Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            assertFalse(policy.validTimeBasedPeriod(period))
        }
    }

    @Test fun timeBasedExpiryIsBoundedAndExclusive() {
        assertEquals(1020.125, policy.codeValidity("012345", 30, 1000.125, 1020.125, 1000.125)?.expiresAtSeconds, "valid")
        assertNotNull(policy.codeValidity("1234567", 30, 1000.0, 1030.0, 1029.999))
        assertNull(policy.codeValidity("012345", 30, 1000.0, 1020.0, 1020.0))
        assertNull(policy.codeValidity("012345", 30, 1000.0, 1030.001, 1000.0))
        assertNull(policy.codeValidity("012345", 86401, 1000.0, 1020.0, 1000.0))
        assertNull(policy.codeValidity("012345", -1, 1000.0, 1020.0, 1000.0))
    }

    @Test fun hotpUsesThirtySecondsFromRequestNotSdkValidity() {
        assertEquals(1030.0, policy.codeValidity("12345678", 0, 1000.0, Double.POSITIVE_INFINITY, 1000.0)?.expiresAtSeconds, "HOTP display window")
        assertNull(policy.codeValidity("12345678", 0, 1000.0, 5000.0, 1030.0))
        assertNull(policy.codeValidity("12345678", 0, 1000.0, 5000.0, 1031.0))
    }

    @Test fun malformedCodesAndNonfiniteClocksFailClosed() {
        for (otp in listOf("", "12345", "123456789", "１２３４５６", "12345x", "12345\n", "12345\u0000", "😀1234")) {
            assertNull(policy.codeValidity(otp, 30, 1000.0, 1020.0, 1000.0))
        }
        for (value in listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            assertNull(policy.codeValidity("123456", 30, value, 1020.0, 1000.0))
            assertNull(policy.codeValidity("123456", 30, 1000.0, value, 1000.0))
            assertNull(policy.codeValidity("123456", 30, 1000.0, 1020.0, value))
            assertNull(policy.codeValidity("123456", 0, value, 1020.0, 1000.0))
        }
    }
}
