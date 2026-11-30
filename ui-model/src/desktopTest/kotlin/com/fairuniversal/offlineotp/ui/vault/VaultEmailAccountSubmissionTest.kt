package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultEmailAccountSubmissionTest {
    private val fields = mapOf("name" to "Mail", "address" to "user@example.test", "inHost" to "imap.example.test",
        "inPort" to "993", "outHost" to "smtp.example.test", "outPort" to "465", "inPass" to "incoming-secret",
        "outPass" to "outgoing-secret", "tags" to "a,b\na\u2028c", "thumbnail" to " custom ", "unrelated" to "must-not-leak")
    private fun controller(values: Map<String, String> = fields) = PortableVaultController().also {
        it.open("emailEditor", 41, false)
        it.replaceDraft(values)
    }

    @Test fun createsWhitelistedOneUseRequestAndParsesTagsInCommon() {
        val controller = controller()
        val request = checkNotNull(controller.beginEmailAccount(false, -1, false, false, 41, true))
        assertTrue(request.creating)
        assertEquals(listOf("a", "b", "a", "c"), request.tags)
        assertEquals("custom", request.thumbnail)
        assertFalse(request.toString().contains("secret"))
        val input = checkNotNull(request.takeFields())
        assertEquals("incoming-secret", input["inPass"])
        assertEquals("outgoing-secret", input["outPass"])
        assertFalse(input.containsKey("unrelated"))
        assertEquals(null, request.takeFields())
        assertFalse(controller.draftSnapshot().containsKey("inPass"))
        assertFalse(controller.draftSnapshot().containsKey("outPass"))
        assertTrue(controller.emailAccountSurface(false, emptyList()).busy)
        assertFalse(controller.change("name", "duplicate", true, false).accepted)
        assertEquals(null, controller.beginEmailAccount(false, -1, false, false, 41, true))
    }

    @Test fun editingRequiresCurrentRevealedEntryAndPreservesBlankPasswordHandoff() {
        for (scenario in 0..4) {
            val controller = controller()
            assertEquals(null, controller.beginEmailAccount(true, if (scenario == 0) -1 else 0,
                scenario != 1, scenario != 2, if (scenario == 3) 42 else 41, scenario != 4))
            assertFalse(controller.draftSnapshot().containsKey("inPass"))
            assertFalse(controller.draftSnapshot().containsKey("outPass"))
        }
        val controller = controller(fields + mapOf("inPass" to "", "outPass" to ""))
        val request = checkNotNull(controller.beginEmailAccount(true, 4294967296L, true, true, 41, true))
        assertFalse(request.creating)
        assertEquals(4294967296L, request.entryIndex)
        assertEquals("", request.takeFields()?.get("inPass"))
    }

    @Test fun invalidFormsRefuseBeforeHandoffAndReleaseCredentials() {
        for (bad in listOf(mapOf("inPort" to "0"), mapOf("outPort" to "65536"), mapOf("outPort" to "bad"),
            mapOf("inAuth" to "NaN"), mapOf("outAuth" to "-1"), mapOf("inEnc" to "3"),
            mapOf("inProto" to "2"), mapOf("outEnc" to "wrong"), mapOf("address" to "invalid"),
            mapOf("inHost" to " "), mapOf("outPass" to "x".repeat(PortableInputBounds.MAX_EMAIL_CREDENTIAL_CHARS + 1)))) {
            val controller = controller(fields + bad)
            assertEquals(null, controller.beginEmailAccount(false, -1, false, false, 41, true))
            assertTrue(controller.submitError.isNotEmpty())
            assertFalse(controller.draftSnapshot().containsKey("inPass"))
            assertFalse(controller.draftSnapshot().containsKey("outPass"))
        }
        val wrong = controller()
        wrong.open("editor", 41, true)
        assertEquals(null, wrong.beginEmailAccount(false, -1, false, false, 41, true))
        assertEquals(null, controller().beginEmailAccount(false, -1, false, false, 41, false))
    }

    @Test fun sharedProjectionRetainsDefaultsModesAndPasswordHints() {
        val controller = controller(fields + mapOf("inProto" to "1", "inEnc" to "1"))
        val surface = controller.emailAccountSurface(true, listOf("Default", "Mail"))
        assertEquals("Edit email account", surface.title)
        assertEquals(3, surface.sections.size)
        val rows = surface.sections.flatMap { it.rows }
        assertEquals("POP3", rows.single { it.key == "emailCycleProto" }.value)
        assertEquals("STARTTLS", rows.single { it.key == "emailCycleInEnc" }.value)
        assertEquals("secure", rows.single { it.key == "inPass" }.kind)
        assertTrue(rows.single { it.key == "outPass" }.title.contains("blank keeps stored"))
        assertEquals("Default,Mail", rows.single { it.key == "thumbnailCatalog" }.value)
    }

    @Test fun failureRetryAndSuccessHaveSharedResultsAndCleanup() {
        val controller = controller()
        val request = checkNotNull(controller.beginEmailAccount(false, -1, false, false, 41, true))
        val failure = controller.completeEmailAccount(request, "failed", "Disk unavailable.", 41, true)
        assertTrue(failure.accepted)
        assertFalse(failure.closeSurface)
        assertEquals("Disk unavailable.", controller.emailAccountSurface(false, emptyList()).message)
        assertEquals(null, request.takeFields())
        controller.change("inPass", "retry-secret", true, false)
        val retry = checkNotNull(controller.beginEmailAccount(false, -1, false, false, 41, true))
        assertFalse(controller.completeEmailAccount(request, "saved", null, 41, true).accepted)
        assertTrue(controller.submitting)
        val saved = controller.completeEmailAccount(retry, "saved", null, 41, true)
        assertTrue(saved.closeSurface)
        assertEquals("Email account saved.", saved.message)
        assertTrue(controller.draftSnapshot().isEmpty())
        assertEquals(null, retry.takeFields())
    }

    @Test fun staleResultsAndCancellationCannotOverwriteANewForm() {
        for (transition in listOf("close", "open", "replace", "session", "locked")) {
            val controller = controller()
            val request = checkNotNull(controller.beginEmailAccount(false, -1, false, false, 41, true))
            when (transition) {
                "close" -> controller.close()
                "open" -> controller.open("editor", 41, false)
                "replace" -> controller.replaceDraft(mapOf("name" to "new"))
            }
            val before = controller.draftSnapshot()
            assertFalse(controller.completeEmailAccount(request, "saved", null,
                if (transition == "session") 42 else 41, transition != "locked").accepted)
            assertEquals(before, controller.draftSnapshot())
            assertEquals(null, request.takeFields())
            assertFalse(controller.submitting)
        }
    }
}
