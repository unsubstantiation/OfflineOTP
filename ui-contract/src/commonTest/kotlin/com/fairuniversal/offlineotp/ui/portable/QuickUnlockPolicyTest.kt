package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The quick unlock's outcome, asserted once for every target.
 *
 * The report was that a failed biometric closed the desktop-to-phone comparison down to "the builds
 * disagree": the phone's frame turned a cancelled page into a terminal screen, the optional
 * enrollment threw away a verified password, and the desktop said a hardware key had failed when the
 * OS prompt had simply been cancelled. Each of those is a decision, so the decision is a value now.
 */
class QuickUnlockPolicyTest {
    private val policy = QuickUnlockPolicy()

    @Test fun aFailedQuickUnlockNeverEndsThePage() {
        for (failure in QuickUnlockFailure.entries) {
            assertEquals(UnlockPageFate.STAY, policy.fate(failure), "$failure ended the unlock page")
            assertTrue(policy.retryable(failure), "$failure has to leave the password page up")
            assertEquals(UnlockFailureKind.BIOMETRIC_FAILED, policy.kind(failure))
        }
        // The whole domain, so a new outcome cannot default into closing the app.
        assertEquals(setOf(QuickUnlockFailure.UNAVAILABLE, QuickUnlockFailure.NOT_ENROLLED,
            QuickUnlockFailure.CANCELLED, QuickUnlockFailure.LOCKED_OUT,
            QuickUnlockFailure.FAILED, QuickUnlockFailure.MISSING),
            QuickUnlockFailure.entries.toSet())
    }

    @Test fun aRetryKeepsTheButtonAndADeadShortcutDoesNot() {
        // The person can answer again: the button stays, and nothing is deleted.
        for (kept in listOf(QuickUnlockFailure.CANCELLED, QuickUnlockFailure.LOCKED_OUT,
                QuickUnlockFailure.FAILED)) {
            assertEquals(QuickUnlockOffer.KEEP, policy.offer(kept), "$kept withdrew the button")
        }
        // Nothing on this device can answer, so offering it again would only fail again. Both phones
        // delete a key that cannot open the vault at the same moment.
        for (withdrawn in listOf(QuickUnlockFailure.UNAVAILABLE, QuickUnlockFailure.NOT_ENROLLED,
                QuickUnlockFailure.MISSING)) {
            assertEquals(QuickUnlockOffer.WITHDRAW, policy.offer(withdrawn), "$withdrawn kept the button")
        }
    }

    @Test fun theOfferFollowsTheDeviceNotTheLastAttempt() {
        // What the lock page draws: the button only with a filed key, the setup choice without one.
        assertTrue(policy.offered(available = true, keyFiled = true))
        assertFalse(policy.offered(available = true, keyFiled = false))
        assertFalse(policy.offered(available = false, keyFiled = true))
        assertTrue(policy.canEnroll(available = true, keyFiled = false))
        assertFalse(policy.canEnroll(available = true, keyFiled = true))
        assertFalse(policy.canEnroll(available = false, keyFiled = false))
    }

    @Test fun aQuickUnlockSaysItsOwnSentenceNotTheHardwareOne() {
        val strings = VaultFailureStrings()
        assertEquals(strings.quickUnlockCancelled, policy.message(QuickUnlockFailure.CANCELLED))
        assertEquals(strings.quickUnlockLockedOut, policy.message(QuickUnlockFailure.LOCKED_OUT))
        assertEquals(strings.quickUnlockUnavailable, policy.message(QuickUnlockFailure.UNAVAILABLE))
        assertEquals(strings.quickUnlockNotEnrolled, policy.message(QuickUnlockFailure.NOT_ENROLLED))
        // A key that is gone and a prompt that refused both read as the same "turn it on again".
        assertEquals(strings.quickUnlockStale, policy.message(QuickUnlockFailure.MISSING))
        assertEquals(strings.quickUnlockStale, policy.message(QuickUnlockFailure.FAILED))
        // A refused prompt is not a hardware key: it never tells the person to check a FIDO PIN.
        for (failure in QuickUnlockFailure.entries) {
            assertFalse(policy.message(failure) == strings.hardwareUnlock, "$failure said hardware")
        }
    }

    @Test fun aTranslatedCatalogueChangesTheWordsNotTheRule() {
        val german = QuickUnlockPolicy(VaultFailureStrings(quickUnlockLockedOut = "Zu viele Versuche. Gib dein Passwort ein."))
        assertEquals("Zu viele Versuche. Gib dein Passwort ein.",
            german.message(QuickUnlockFailure.LOCKED_OUT))
        assertEquals(QuickUnlockOffer.KEEP, german.offer(QuickUnlockFailure.LOCKED_OUT))
        assertEquals(UnlockPageFate.STAY, german.fate(QuickUnlockFailure.LOCKED_OUT))
    }

    @Test fun thePolicyNeverPrintsItself() {
        // No sentence, no secret: the value names itself and nothing else.
        assertFalse(policy.toString().contains("Biometric", ignoreCase = true))
        assertFalse(policy.toString().contains("password", ignoreCase = true))
        assertEquals("QuickUnlockPolicy(redacted)", policy.toString())
    }
}
