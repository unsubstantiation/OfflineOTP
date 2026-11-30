package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.portable.PortableVaultController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultEmailPasswordsSubmissionTest {
    private fun controller() = PortableVaultController().also {
        it.open("emailPasswordEdit", 12, false)
        it.replaceDraft(mapOf("identityCount" to "2", "inPass" to "incoming-secret", "outPass:0" to "outgoing-secret"))
    }

    @Test fun requestIsRedactedSingleUseAndPreservesBlankIdentityCredentials() {
        val controller = controller()
        val request = checkNotNull(controller.beginEmailPasswords(4294967296L, true, true, 2, 12, true))
        assertEquals(4294967296L, request.entryIndex)
        assertFalse(request.toString().contains("secret"))
        assertEquals(mapOf("identityCount" to "2"), controller.draftSnapshot())
        val credentials = checkNotNull(request.takeCredentials())
        assertEquals("incoming-secret", credentials.incoming)
        assertEquals(listOf("outgoing-secret", ""), credentials.outgoing)
        assertEquals(null, request.takeCredentials())
        assertTrue(controller.emailPasswordSurface().busy)
        assertFalse(controller.change("inPass", "duplicate", true, false).accepted)
        assertEquals(null, controller.beginEmailPasswords(0, true, true, 2, 12, true))
    }

    @Test fun admissionFailsClosedAndReleasesSecrets() {
        for (scenario in 0..6) {
            val controller = controller()
            val request = controller.beginEmailPasswords(if (scenario == 0) -1 else 0,
                scenario != 1, scenario != 2, if (scenario == 3) 0 else if (scenario == 4) 129 else 2,
                if (scenario == 5) 13 else 12, scenario != 6)
            assertEquals(null, request)
            assertEquals("The email entry or session changed. Close and reopen the editor.", controller.submitError)
            assertEquals(mapOf("identityCount" to "2"), controller.draftSnapshot())
        }
        val wrong = controller()
        wrong.open("editor", 12, true)
        assertEquals(null, wrong.beginEmailPasswords(0, true, true, 2, 12, true))
        assertFalse(wrong.draftSnapshot().containsKey("inPass"))
    }

    @Test fun boundsAndUnknownOutgoingPositionsAreValidatedBeforeHandoff() {
        for (fields in listOf(
            mapOf("inPass" to "x".repeat(PortableInputBounds.MAX_EMAIL_CREDENTIAL_CHARS + 1)),
            mapOf("outPass:1" to "x".repeat(PortableInputBounds.MAX_EMAIL_CREDENTIAL_CHARS + 1)),
            mapOf("outPass:2" to "unexpected"), mapOf("outPass:01" to "unexpected"))) {
            val controller = controller()
            controller.replaceDraft(fields)
            assertEquals(null, controller.beginEmailPasswords(0, true, true, 2, 12, true))
            assertTrue(controller.draftSnapshot().isEmpty())
            assertEquals("Invalid email credentials. Re-enter changes to retry.", controller.submitError)
        }
        val controller = controller()
        controller.replaceDraft(mapOf("inPass" to "x".repeat(PortableInputBounds.MAX_EMAIL_CREDENTIAL_CHARS)))
        assertTrue(controller.beginEmailPasswords(0, true, true, 128, 12, true) != null)
    }

    @Test fun failureRetryAndSuccessHaveCommonResultsAndCleanup() {
        val controller = controller()
        val request = checkNotNull(controller.beginEmailPasswords(0, true, true, 2, 12, true))
        val failure = controller.completeEmailPasswords(request, "failed", "Disk unavailable.", 12, true)
        assertTrue(failure.accepted)
        assertFalse(failure.closeSurface)
        assertEquals("Disk unavailable.", controller.emailPasswordSurface().message)
        assertEquals(null, request.takeCredentials())
        controller.change("inPass", "retry", true, false)
        val retry = checkNotNull(controller.beginEmailPasswords(0, true, true, 2, 12, true))
        assertFalse(controller.completeEmailPasswords(request, "saved", null, 12, true).accepted)
        assertTrue(controller.submitting)
        val success = controller.completeEmailPasswords(retry, "saved", null, 12, true)
        assertTrue(success.closeSurface)
        assertEquals("Email credentials updated.", success.message)
        assertTrue(controller.draftSnapshot().isEmpty())
        assertEquals(null, retry.takeCredentials())
    }

    @Test fun cancellationAndStaleResultsCannotOverwriteANewEditor() {
        for (transition in listOf("close", "open", "replace", "session", "locked")) {
            val controller = controller()
            val request = checkNotNull(controller.beginEmailPasswords(0, true, true, 2, 12, true))
            when (transition) {
                "close" -> controller.close()
                "open" -> controller.open("editor", 12, false)
                "replace" -> controller.replaceDraft(mapOf("issuer" to "new"))
            }
            val before = controller.draftSnapshot()
            assertFalse(controller.completeEmailPasswords(request, "saved", null,
                if (transition == "session") 13 else 12, transition != "locked").accepted)
            assertEquals(null, request.takeCredentials())
            assertEquals(before, controller.draftSnapshot())
            assertFalse(controller.submitting)
        }
    }
}
