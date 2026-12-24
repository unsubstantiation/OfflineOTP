package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class VaultCardPolicyTest {
    @Test fun otpClassificationPinAndPreviousVisibilityAreCommon() {
        for (kind in listOf("TOTP", "HOTP", "MOTP", "STEAM")) assertTrue(VaultCardPolicy.isOtp(kind))
        for (kind in listOf("NOTE", "SSH_KEY", "PASSWORD", "EMAIL", "unknown")) assertFalse(VaultCardPolicy.isOtp(kind))
        assertTrue(VaultCardPolicy.pinRequired("MOTP", false))
        assertFalse(VaultCardPolicy.hasCode("MOTP", true, true))
        for (kind in listOf("TOTP", "STEAM")) {
            assertTrue(VaultCardPolicy.previousAllowed(kind, true, true))
            assertFalse(VaultCardPolicy.previousAllowed(kind, true, false))
            assertFalse(VaultCardPolicy.previousAllowed(kind, false, true))
        }
        assertFalse(VaultCardPolicy.previousAllowed("MOTP", true, true))
        assertFalse(VaultCardPolicy.previousAllowed("HOTP", true, true))
    }
    @Test fun countdownUsesTheActualTimeBasedStep() {
        assertFalse(VaultCardPolicy.showCountdown("HOTP", 60, true))
        assertFalse(VaultCardPolicy.customPeriod("NOTE", 60))
        assertTrue(VaultCardPolicy.customPeriod("MOTP", 30))
        assertTrue(VaultCardPolicy.showCountdown("TOTP", 60, false))
        assertTrue(VaultCardPolicy.showCountdown("TOTP", 30, true))
        assertFalse(VaultCardPolicy.showCountdown("TOTP", 30, false))
    }
    @Test fun copyDecisionsUseCapabilitiesAndContentWithoutLeakingValues() {
        assertFalse(VaultCardPolicy.copyable("NOTE", false, false, false, false))
        assertTrue(VaultCardPolicy.copyable("NOTE", false, false, true, false))
        assertTrue(VaultCardPolicy.copyable("SSH_KEY", false, false, false, true))
        assertFalse(VaultCardPolicy.copyable("HOTP", true, false, false, false))
        assertTrue(VaultCardPolicy.copyable("TOTP", true, true, false, false))
    }
    @Test fun theCounterWaitsForTheReveal() {
        assertEquals("", VaultCardPolicy.counterLabel("HOTP", 42, false))
        assertEquals("42", VaultCardPolicy.counterLabel("HOTP", 42, true))
    }
}
