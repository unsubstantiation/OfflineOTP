package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VaultCardCodeProjectionTest {
    private fun facts(revealed: Boolean, token: String? = "123 456", pin: Boolean = false,
                      counter: Boolean = false) = VaultCardCodeFacts(
        token = token, previousToken = "654 321", revealed = revealed, isOtp = true,
        pinRequired = pin, hasCounter = counter, countdownEligible = token != null,
        progress = .5f, remainingSeconds = 15, expiring = false)

    @Test fun concealedAndRevealedFramesShareCodeRowAndMasking() {
        val concealed = VaultCardCodeProjection.from(facts(false))
        assertTrue(concealed.showCodeArea)
        assertFalse(concealed.tokenVisible)
        assertNull(concealed.previousToken)
        val frame = VaultCardContent("entry", token = concealed.token,
            tokenVisible = concealed.tokenVisible, previousToken = concealed.previousToken)
        assertEquals("••• •••", frame.token)
        val shown = VaultCardCodeProjection.from(facts(true))
        assertTrue(shown.tokenVisible)
        assertEquals("654 321", shown.previousToken)
        assertEquals(15, shown.remainingSeconds)
        assertEquals("VaultCardCodeFacts(redacted)", facts(true).toString())
        assertEquals("VaultCardCodeProjection(redacted)", shown.toString())
    }

    @Test fun pinAndCounterRowsNeedRevealWithoutACode() {
        for ((pin, counter) in listOf(true to false, false to true)) {
            val hidden = VaultCardCodeProjection.from(facts(false, token = null, pin = pin, counter = counter))
            val shown = VaultCardCodeProjection.from(facts(true, token = null, pin = pin, counter = counter))
            assertFalse(hidden.showCodeArea)
            assertTrue(shown.showCodeArea)
            assertFalse(hidden.tokenVisible)
            assertFalse(hidden.pinRequired)
            assertEquals(pin, shown.pinRequired)
            assertFalse(shown.showCountdown)
        }
    }

    @Test fun theCountdownAndTheExpiryWarningWaitForTheReveal() {
        fun expiring(revealed: Boolean) = VaultCardCodeProjection.from(VaultCardCodeFacts(
            token = "123 456", previousToken = null, revealed = revealed, isOtp = true,
            pinRequired = false, hasCounter = false, countdownEligible = true,
            progress = .1f, remainingSeconds = 3, expiring = true))
        assertTrue(expiring(true).showCountdown)
        assertTrue(expiring(true).expiring)
        assertFalse(expiring(false).showCountdown)
        assertFalse(expiring(false).expiring)
    }
}
