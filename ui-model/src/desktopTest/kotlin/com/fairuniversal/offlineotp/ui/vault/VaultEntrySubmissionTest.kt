package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultEntrySubmissionTest {
    private fun controller(kind: String = "TOTP") = PortableVaultController().also {
        it.open("editor", 51, false)
        it.replaceDraft(mapOf("type" to kind, "label" to "Entry", "secret" to "secret-value", "pin" to "pin-value",
            "hiddenLabel" to "hidden-value", "privateKey" to "private-value", "sshPassword" to "password-value",
            "tags" to "a,b\na", "thumbnail" to " custom ", "unrelated" to "must-not-leak"))
    }

    @Test fun requestIsWhitelistedAndAllSensitiveDraftValuesLeaveOnAdmission() {
        val controller = controller()
        val request = checkNotNull(controller.beginEntry(false, -1, false, false, null, "TOTP", 51, true))
        assertTrue(request.creating)
        assertEquals("TOTP", request.kind)
        assertEquals(listOf("a", "b", "a"), request.tags)
        assertEquals("custom", request.thumbnail)
        assertFalse(request.toString().contains("secret-value"))
        for (key in listOf("secret", "pin", "hiddenLabel", "privateKey", "sshPassword")) {
            assertFalse(controller.draftSnapshot().containsKey(key))
        }
        val fields = checkNotNull(request.takeFields())
        assertEquals("secret-value", fields["secret"])
        assertEquals("private-value", fields["privateKey"])
        assertFalse(fields.containsKey("unrelated"))
        assertEquals(null, request.takeFields())
        assertFalse(controller.change("label", "duplicate", true, false).accepted)
        assertEquals(null, controller.beginEntry(false, -1, false, false, null, "TOTP", 51, true))
    }

    @Test fun editAdmissionRequiresRevealedMatchingEntryAndCurrentSession() {
        for (scenario in 0..5) {
            val controller = controller()
            assertEquals(null, controller.beginEntry(true, if (scenario == 0) -1 else 0, scenario != 1, scenario != 2,
                if (scenario == 3) null else "TOTP", "TOTP", if (scenario == 4) 52 else 51, scenario != 5))
            assertEquals("The entry or session changed. Close and reopen the editor.", controller.submitError)
            assertFalse(controller.draftSnapshot().containsKey("secret"))
        }
        val valid = checkNotNull(controller().beginEntry(true, 4294967296L, true, true, "TOTP", "TOTP", 51, true))
        assertEquals(4294967296L, valid.entryIndex)
        assertFalse(valid.creating)
        val wrong = controller()
        wrong.open("emailEditor", 51, true)
        assertEquals(null, wrong.beginEntry(false, -1, false, false, null, "TOTP", 51, true))
    }

    @Test fun typeChangesAreOtpOnlyAndRequireANewSecret() {
        for (kind in listOf("TOTP", "HOTP", "STEAM", "MOTP")) {
            assertTrue(controller(kind).beginEntry(true, 0, true, true, "TOTP", "TOTP", 51, true) != null)
        }
        val unsupported = controller("NOTE")
        assertEquals(null, unsupported.beginEntry(true, 0, true, true, "TOTP", "TOTP", 51, true))
        assertEquals("Only OTP types can be changed.", unsupported.submitError)
        val blank = controller("HOTP")
        blank.change("secret", "  ", true, false)
        assertEquals(null, blank.beginEntry(true, 0, true, true, "TOTP", "TOTP", 51, true))
        assertEquals("Re-enter the secret when changing OTP type.", blank.submitError)
        assertEquals(null, controller("EMAIL").beginEntry(false, -1, false, false, null, "TOTP", 51, true))
        for (kind in listOf("NOTE", "SSH_KEY")) {
            assertTrue(controller(kind).beginEntry(false, -1, false, false, null, kind, 51, true) != null)
        }
    }

    @Test fun failuresRetryAndSuccessAreCommonCompletionDecisions() {
        val controller = controller()
        val request = checkNotNull(controller.beginEntry(false, -1, false, false, null, "TOTP", 51, true))
        val failed = controller.completeEntry(request, false, "Invalid secret.", 51, true)
        assertTrue(failed.accepted)
        assertFalse(failed.closeSurface)
        assertEquals("Invalid secret.", controller.submitError)
        assertEquals(null, request.takeFields())
        controller.change("secret", "retry", true, false)
        val retry = checkNotNull(controller.beginEntry(false, -1, false, false, null, "TOTP", 51, true))
        assertFalse(controller.completeEntry(request, true, null, 51, true).accepted)
        assertTrue(controller.submitting)
        val saved = controller.completeEntry(retry, true, null, 51, true)
        assertTrue(saved.closeSurface)
        assertEquals("Entry saved.", saved.message)
        assertTrue(controller.draftSnapshot().isEmpty())
        assertEquals(null, retry.takeFields())
    }

    @Test fun cancelledAndStaleResultsCannotOverwriteNewForms() {
        for (transition in listOf("close", "open", "replace", "session", "locked")) {
            val controller = controller()
            val request = checkNotNull(controller.beginEntry(false, -1, false, false, null, "TOTP", 51, true))
            when (transition) {
                "close" -> controller.close()
                "open" -> controller.open("emailEditor", 51, false)
                "replace" -> controller.replaceDraft(mapOf("label" to "new"))
            }
            val before = controller.draftSnapshot()
            assertFalse(controller.completeEntry(request, true, null, if (transition == "session") 52 else 51,
                transition != "locked").accepted)
            assertEquals(before, controller.draftSnapshot())
            assertEquals(null, request.takeFields())
            assertFalse(controller.submitting)
        }
    }
}
