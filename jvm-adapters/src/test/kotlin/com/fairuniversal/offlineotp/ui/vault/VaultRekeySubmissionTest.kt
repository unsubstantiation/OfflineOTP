package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultRekeySubmissionTest {
    private fun controller() = PortableVaultController().also {
        it.open("passwordChange", 61, false)
        it.replaceDraft(mapOf("current" to "old-secret", "next" to "new-secret", "confirmation" to "new-secret"))
    }

    @Test fun validationIsSharedAndRejectedCredentialsLeaveDraft() {
        for ((next, confirmation) in listOf("short" to "short", "x".repeat(1025) to "x".repeat(1025),
            "new-secret" to "mismatch", "old-secret" to "old-secret")) {
            val controller = controller()
            controller.replaceDraft(mapOf("current" to "old-secret", "next" to next, "confirmation" to confirmation))
            assertEquals(null, controller.beginRekey(61, true))
            assertTrue(controller.submitError.isNotEmpty())
            assertTrue(controller.draftSnapshot().isEmpty())
        }
        assertEquals(null, PortableRekeyInput.validationError("old-secret", "12345678", "12345678"))
        assertEquals(null, PortableRekeyInput.validationError("old-secret", "x".repeat(1024), "x".repeat(1024)))
        assertTrue(PortableRekeyInput.validationError("", "new-secret", "new-secret") != null)
        assertTrue(PortableRekeyInput.validationError("x".repeat(1025), "new-secret", "new-secret") != null)
    }

    @Test fun credentialsAreRedactedOneUseAndDoNotPermitSessionPreservationBeforeExecution() {
        val controller = controller()
        val request = checkNotNull(controller.beginRekey(61, true))
        assertTrue(controller.draftSnapshot().isEmpty())
        assertFalse(request.toString().contains("secret"))
        assertFalse(controller.preservesExecutingRekey(62))
        val credentials = checkNotNull(request.takeCredentials())
        assertEquals("old-secret", credentials.current)
        assertEquals("new-secret", credentials.next)
        assertFalse(credentials.toString().contains("secret"))
        assertEquals(null, request.takeCredentials())
        assertTrue(controller.preservesExecutingRekey(62))
        assertFalse(controller.preservesExecutingRekey(61))
        assertFalse(controller.preservesExecutingRekey(63))
        assertTrue(controller.rekeySurface().busy)
        assertFalse(controller.change("current", "duplicate", true, false).accepted)
        assertEquals(null, controller.beginRekey(61, true))
    }

    @Test fun successfulRekeyRequiresExactlyOneAuthorityTransitionAndInvalidatesRememberedBackups() {
        val controller = controller()
        val request = checkNotNull(controller.beginRekey(61, true))
        request.takeCredentials()
        val completion = controller.completeRekey(request, "saved", "Vault password updated. Turn quick unlock back on if desired.", 62, true)
        assertTrue(completion.accepted)
        assertTrue(completion.closeSurface)
        assertTrue(completion.invalidateRememberedBackups)
        assertTrue(completion.message.contains("quick unlock"))
        assertTrue(completion.message.contains("Reconfigure remembered backups"))
        assertEquals("", controller.navigation.key)
        assertFalse(controller.preservesExecutingRekey(62))
        assertFalse(controller.completeRekey(request, "saved", null, 62, true).accepted)
        for ((generation, authorized) in listOf(61L to true, 63L to true, 62L to false)) {
            val invalid = controller()
            val pending = checkNotNull(invalid.beginRekey(61, true))
            pending.takeCredentials()
            assertFalse(invalid.completeRekey(pending, "saved", null, generation, authorized).accepted)
            assertFalse(invalid.submitting)
        }
    }

    @Test fun uncertainPersistenceRequiresRevocationAndNeverOffersRetryAsUnchanged() {
        val controller = controller()
        val request = checkNotNull(controller.beginRekey(61, true))
        request.takeCredentials()
        val completion = controller.completeRekey(request, "uncertain", "must-not-replace-recovery-guidance", 62, false)
        assertTrue(completion.accepted)
        assertTrue(completion.closeSurface)
        assertFalse(completion.invalidateRememberedBackups)
        assertEquals(VaultControllerStrings().rekeyRecovery, completion.message)
        assertEquals("", controller.navigation.key)
        val invalid = controller()
        val pending = checkNotNull(invalid.beginRekey(61, true))
        pending.takeCredentials()
        assertFalse(invalid.completeRekey(pending, "uncertain", null, 61, true).accepted)
    }

    @Test fun ordinaryFailureRetriesOnlyWithinTheSameSession() {
        val controller = controller()
        val request = checkNotNull(controller.beginRekey(61, true))
        request.takeCredentials()
        val failed = controller.completeRekey(request, "failed", "The current password is incorrect.", 61, true)
        assertTrue(failed.accepted)
        assertFalse(failed.closeSurface)
        assertEquals("The current password is incorrect.", controller.rekeySurface().message)
        assertEquals(null, controller.beginRekey(61, true))
        controller.replaceDraft(mapOf("current" to "old-secret", "next" to "new-secret", "confirmation" to "new-secret"))
        val retry = checkNotNull(controller.beginRekey(61, true))
        assertFalse(controller.completeRekey(request, "saved", null, 62, true).accepted)
        assertTrue(controller.submitting)
        retry.takeCredentials()
        assertTrue(controller.completeRekey(retry, "saved", null, 62, true).accepted)
    }

    @Test fun invalidAdmissionCancellationAndStaleResultsReleaseCredentials() {
        assertEquals(null, controller().beginRekey(62, true))
        assertEquals(null, controller().beginRekey(61, false))
        val wrong = controller()
        wrong.open("editor", 61, true)
        assertEquals(null, wrong.beginRekey(61, true))
        for (transition in listOf("close", "open", "replace")) {
            val controller = controller()
            val request = checkNotNull(controller.beginRekey(61, true))
            request.takeCredentials()
            when (transition) {
                "close" -> controller.close()
                "open" -> controller.open("editor", 62, false)
                "replace" -> controller.replaceDraft(mapOf("label" to "new"))
            }
            val before = controller.draftSnapshot()
            assertFalse(controller.preservesExecutingRekey(62))
            assertFalse(controller.completeRekey(request, "saved", null, 62, true).accepted)
            assertEquals(before, controller.draftSnapshot())
            assertEquals(null, request.takeCredentials())
        }
    }
}
