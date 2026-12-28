package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The one rule for a failed unlock attempt, asserted once for every target.
 *
 * The report was that a wrong password and a failed biometric prompt closed the app. On the phone the
 * authentication activity finished itself and the frame read that as a terminal failure; the desktop
 * and the iPhone kept their page. Any of the three can drift again unless the decision is a value
 * rather than a code path per host, which is what these assertions hold.
 */
class UnlockRetryPolicyTest {
    private val policy = UnlockRetryPolicy()

    @Test fun aFailedAttemptKeepsThePage() {
        for (retryable in listOf(UnlockFailureKind.WRONG_PASSWORD, UnlockFailureKind.BIOMETRIC_FAILED,
                UnlockFailureKind.HARDWARE_FAILED, UnlockFailureKind.INTERNAL)) {
            assertEquals(UnlockPageFate.STAY, policy.fate(retryable), "$retryable ended the page")
            assertTrue(policy.retryable(retryable), "$retryable has to allow another attempt")
        }
    }

    @Test fun onlyADeadEndEndsThePage() {
        for (terminal in listOf(UnlockFailureKind.CREDENTIALS_MISSING, UnlockFailureKind.VAULT_UNREADABLE)) {
            assertEquals(UnlockPageFate.END, policy.fate(terminal), "$terminal should end the page")
            assertFalse(policy.retryable(terminal))
        }
        // The two sets are the whole domain: a new kind cannot default into "close the app".
        assertEquals(UnlockFailureKind.entries.toSet(),
            setOf(UnlockFailureKind.CREDENTIALS_MISSING, UnlockFailureKind.VAULT_UNREADABLE,
                UnlockFailureKind.WRONG_PASSWORD, UnlockFailureKind.BIOMETRIC_FAILED,
                UnlockFailureKind.HARDWARE_FAILED, UnlockFailureKind.INTERNAL))
    }

    @Test fun aRetrySaysTheSharedSentence() {
        // The phone's translated face of `settings_toast_biometric_wrong_password` is these words.
        assertEquals(VaultSentences.controller.authenticationFailed,
            policy.message(UnlockFailureKind.WRONG_PASSWORD))
        assertEquals(policy.message(UnlockFailureKind.WRONG_PASSWORD),
            policy.wrongPasswordMessage(), "the sentence Swift reads is the one Kotlin reads")
        // A prompt that failed, was cancelled or is locked out reads as a password the vault refused:
        // there is no second sentence to translate.
        assertEquals(policy.message(UnlockFailureKind.WRONG_PASSWORD),
            policy.message(UnlockFailureKind.BIOMETRIC_FAILED))
        assertEquals(policy.message(UnlockFailureKind.INTERNAL),
            policy.message(UnlockFailureKind.WRONG_PASSWORD))
        // A hardware key has its own shared sentence, because the fix is different (check the key).
        assertEquals(VaultFailureStrings().unlock(VaultOpenFailureKind.HARDWARE),
            policy.message(UnlockFailureKind.HARDWARE_FAILED))
        // A prompt that failed is the same kind of event as a password that did not fit.
        assertTrue(policy.retryable(UnlockFailureKind.BIOMETRIC_FAILED))
    }

    @Test fun aTranslatedCatalogueChangesTheWordsNotTheRule() {
        val german = UnlockRetryPolicy(VaultFailureStrings(
            controller = VaultSentences.controller.copy(authenticationFailed = "Dieses Passwort öffnet diesen Tresor nicht.")))
        assertEquals("Dieses Passwort öffnet diesen Tresor nicht.",
            german.wrongPasswordMessage())
        assertTrue(german.retryable(UnlockFailureKind.WRONG_PASSWORD))
        assertFalse(german.retryable(UnlockFailureKind.VAULT_UNREADABLE))
    }

    @Test fun thePolicyNeverPrintsItself() {
        assertFalse(policy.toString().contains("password", ignoreCase = true))
        assertEquals("UnlockRetryPolicy(redacted)", policy.toString())
    }

    @Test fun aPageThatEndedWithoutAKeyBringsThePasswordBack() {
        // The frame's half of the same rule: an interrupted page is not a verdict.
        assertEquals(UnlockFrameFate.REOPEN_PAGE, policy.frameFate(UnlockPageExit.UNFINISHED))
        assertEquals(UnlockFrameFate.LEAVE_APP, policy.frameFate(UnlockPageExit.DELIBERATE))
        assertEquals(UnlockFrameFate.SHOW_DEAD_END, policy.frameFate(UnlockPageExit.DEAD_END))
        // Only the deliberate leave and the acknowledged dead end end the app.
        assertEquals(UnlockPageExit.entries.toSet(),
            setOf(UnlockPageExit.DELIBERATE, UnlockPageExit.DEAD_END, UnlockPageExit.UNFINISHED))
    }
}
