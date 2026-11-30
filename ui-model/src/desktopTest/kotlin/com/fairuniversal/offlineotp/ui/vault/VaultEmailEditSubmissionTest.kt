package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultEmailEditSubmissionTest {
    private val initial = PortableEmailEditDraft(issuer = "Email", label = "Account", tags = "one\ntwo",
        account = listOf(PortableEmailField("protocol", "0", "NUMBER"), PortableEmailField("pop", "false", "BOOLEAN"),
            PortableEmailField("password", "original-secret"), PortableEmailField("opaque", "{\"x\":1}", "OBJECT")),
        identities = listOf(listOf(PortableEmailField("password", "smtp-secret")),
            listOf(PortableEmailField("opaque:field", "9007199254740993", "NUMBER"))))
    private fun controller() = PortableVaultController().also {
        it.open("emailEdit", 21, false)
        it.replaceDraft(mapOf("issuer" to "Renamed", "acctVal:0" to "1", "acctVal:2" to "replacement-secret",
            "idVal:1:0" to "9007199254740995", "unrelated" to "not-in-request"))
    }

    @Test fun mergesTypedFieldsAndLinkedFlagsWithoutDroppingOpaqueOrUntouchedValues() {
        val controller = controller()
        val request = checkNotNull(controller.beginEmailEdit(4294967296L, true, true, initial, 21, true))
        assertEquals(4294967296L, request.entryIndex)
        assertFalse(request.toString().contains("secret"))
        assertFalse(controller.draftSnapshot().keys.any { it.startsWith("acctVal:") || it.startsWith("idVal:") })
        val input = checkNotNull(request.takeInput())
        assertEquals("Renamed", input.issuer)
        assertEquals("Account", input.label)
        assertEquals(listOf("1", "true", "replacement-secret", "{\"x\":1}"), input.account.map { it.value })
        assertEquals("smtp-secret", input.identities[0][0].value)
        assertEquals("9007199254740995", input.identities[1][0].value)
        assertEquals("NUMBER", input.identities[1][0].kind)
        assertEquals(listOf("one", "two"), input.tagValues())
        assertEquals(null, request.takeInput())
        assertTrue(controller.emailEditSurface(initial, emptyList()).busy)
        assertFalse(controller.change("issuer", "duplicate", true, false).accepted)
        assertEquals(null, controller.beginEmailEdit(0, true, true, initial, 21, true))
    }

    @Test fun admissionRequiresMatchingRevealedEntryAndCurrentAuthorizedSession() {
        for (scenario in 0..6) {
            val controller = controller()
            assertEquals(null, controller.beginEmailEdit(if (scenario == 0) -1 else 0,
                scenario != 1, scenario != 2, if (scenario == 3) null else initial,
                if (scenario == 4) 22 else 21, scenario != 5 && scenario != 6))
            assertEquals("The email entry or session changed. Close and reopen the editor.", controller.submitError)
            assertFalse(controller.draftSnapshot().keys.any { it.startsWith("acctVal:") || it.startsWith("idVal:") })
        }
        val wrong = controller()
        wrong.open("editor", 21, true)
        assertEquals(null, wrong.beginEmailEdit(0, true, true, initial, 21, true))
    }

    @Test fun rejectsOutOfRangeAndNoncanonicalFieldIndicesAndOversizedInputs() {
        for (fields in listOf(mapOf("acctVal:4" to "bad"), mapOf("acctVal:01" to "bad"),
            mapOf("idVal:2:0" to "bad"), mapOf("idVal:0:1" to "bad"),
            mapOf("acctVal:0" to "x".repeat(PortableInputBounds.MAX_EMAIL_BYTES + 1)))) {
            val controller = controller()
            controller.replaceDraft(fields)
            assertEquals(null, controller.beginEmailEdit(0, true, true, initial, 21, true))
            assertTrue(controller.draftSnapshot().isEmpty())
            assertEquals("Invalid email entry. Check field values and JSON structure.", controller.submitError)
        }
    }

    @Test fun projectionIsCommonAndPreservesFieldNamesWithColons() {
        val controller = controller()
        val surface = controller.emailEditSurface(initial, listOf("Default", "Email"))
        assertEquals("emailEdit", surface.key)
        assertEquals(listOf("Entry", "Incoming account", "SMTP identity #1", "SMTP identity #2"), surface.sections.map { it.title })
        assertEquals("Renamed", surface.sections[0].rows[0].value)
        assertEquals("replacement-secret", surface.sections[1].rows[2].value)
        assertEquals("id:1:0:NUMBER:opaque:field", surface.sections[3].rows[0].key)
        assertEquals("9007199254740995", surface.sections[3].rows[0].value)
    }

    @Test fun failuresAndRetriesHaveCommonResultsAndClearSnapshots() {
        val controller = controller()
        val request = checkNotNull(controller.beginEmailEdit(0, true, true, initial, 21, true))
        val failed = controller.completeEmailEdit(request, "failed", "Disk unavailable.", 21, true)
        assertTrue(failed.accepted)
        assertFalse(failed.closeSurface)
        assertEquals("Disk unavailable.", controller.emailEditSurface(initial, emptyList()).message)
        assertEquals(null, request.takeInput())
        controller.change("label", "retry", true, false)
        val retry = checkNotNull(controller.beginEmailEdit(0, true, true, initial, 21, true))
        assertFalse(controller.completeEmailEdit(request, "saved", null, 21, true).accepted)
        assertTrue(controller.submitting)
        val success = controller.completeEmailEdit(retry, "saved", null, 21, true)
        assertTrue(success.closeSurface)
        assertEquals("Email entry updated.", success.message)
        assertEquals(null, retry.takeInput())
        assertTrue(controller.draftSnapshot().isEmpty())
    }

    @Test fun cancellationAndLateResultsCannotMutateANewerForm() {
        for (transition in listOf("close", "open", "replace", "session", "locked")) {
            val controller = controller()
            val request = checkNotNull(controller.beginEmailEdit(0, true, true, initial, 21, true))
            when (transition) {
                "close" -> controller.close()
                "open" -> controller.open("editor", 21, false)
                "replace" -> controller.replaceDraft(mapOf("issuer" to "new"))
            }
            val before = controller.draftSnapshot()
            assertFalse(controller.completeEmailEdit(request, "saved", null,
                if (transition == "session") 22 else 21, transition != "locked").accepted)
            assertEquals(before, controller.draftSnapshot())
            assertFalse(controller.submitting)
            assertEquals(null, request.takeInput())
        }
    }
}
