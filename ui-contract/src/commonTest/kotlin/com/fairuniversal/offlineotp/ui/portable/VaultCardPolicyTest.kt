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
    @Test fun countdownUsesActualTimeBasedStepAndMaskingPolicy() {
        assertFalse(VaultCardPolicy.showCountdown("HOTP", 60, true, true, false))
        assertFalse(VaultCardPolicy.customPeriod("NOTE", 60))
        assertTrue(VaultCardPolicy.customPeriod("MOTP", 30))
        assertTrue(VaultCardPolicy.showCountdown("TOTP", 60, false, true, true))
        assertFalse(VaultCardPolicy.showCountdown("TOTP", 60, false, false, true))
        assertFalse(VaultCardPolicy.showCountdown("TOTP", 30, false, true, false))
    }
    @Test fun copyDecisionsUseCapabilitiesAndContentWithoutLeakingValues() {
        assertFalse(VaultCardPolicy.copyable("NOTE", false, false, false, false))
        assertTrue(VaultCardPolicy.copyable("NOTE", false, false, true, false))
        assertTrue(VaultCardPolicy.copyable("SSH_KEY", false, false, false, true))
        assertFalse(VaultCardPolicy.copyable("HOTP", true, false, false, false))
        assertTrue(VaultCardPolicy.copyable("TOTP", true, true, false, false))
    }
    @Test fun labelsAndMetadataRespectRevealAndCounterSemantics() {
        assertEquals("", VaultCardPolicy.subtitle("issuer", "label", false))
        assertEquals("label", VaultCardPolicy.subtitle("issuer", "label", true))
        assertEquals("", VaultCardPolicy.counterLabel("HOTP", 42, false))
        assertEquals("42", VaultCardPolicy.counterLabel("HOTP", 42, true))
        assertEquals("HOTP · counter 42", VaultCardPolicy.metadata("HOTP", 0, true, true, 42))
        assertEquals("TOTP · 7s", VaultCardPolicy.metadata("TOTP", 7, true, false, 42))
    }
}
