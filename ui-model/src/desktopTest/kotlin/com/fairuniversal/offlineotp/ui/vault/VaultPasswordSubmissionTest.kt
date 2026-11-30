package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableSurfaceState
import com.fairuniversal.offlineotp.ui.portable.PortableVaultController
import com.fairuniversal.offlineotp.ui.portable.VaultOperationSurfaces
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultPasswordSubmissionTest {
    private fun controller(creating: Boolean): PortableVaultController = PortableVaultController().also {
        it.open(if (creating) "passwordCreate" else "passwordEdit:opaque-id", 18, false)
        it.replaceDraft(mapOf("issuer" to "Site", "url" to "https://example.test", "username" to "user",
            "password" to "password-secret", "pwColVal:0" to "foreign-secret", "note" to "private note",
            "tags" to " a, b\na\u2028c ", "thumbnail" to " brand ", "not-a-field" to "must-not-leak"))
    }

    @Test fun passwordCreateFormIsSharedAndUsesSecurePasswordField() {
        val screen = VaultOperationSurfaces().passwordCreate(mapOf("issuer" to "Site", "password" to "draft-secret"), listOf("a", "b"))
        assertEquals("passwordCreate", screen.key)
        assertEquals("Add", screen.confirmLabel)
        val rows = screen.sections.single().rows
        assertEquals(listOf("issuer", "url", "username", "password", "note", "tags", "thumbnail", "thumbnailCatalog"), rows.map { it.key })
        assertEquals("secure", rows.single { it.key == "password" }.kind)
        assertEquals("a,b", rows.last().value)
    }

    @Test fun creationRequiresPasswordAndDisplayIdentityButNeverRetainsRejectedCredentials() {
        val controller = controller(true)
        controller.replaceDraft(mapOf("issuer" to "Site"))
        assertEquals(null, controller.beginPasswordEntry(-1, false, false, 18, true))
        assertEquals("Enter a password to add.", controller.submitError)
        controller.replaceDraft(mapOf("password" to "secret", "issuer" to "  ", "pwColVal:2" to "foreign"))
        assertEquals(null, controller.beginPasswordEntry(-1, false, false, 18, true))
        assertEquals("Enter a title, URL, or username.", controller.submitError)
        assertFalse(controller.draftSnapshot().containsKey("password"))
        assertFalse(controller.draftSnapshot().keys.any { it.startsWith("pwColVal:") })
        for (field in listOf("issuer", "url", "username")) {
            val accepted = controller(true)
            accepted.replaceDraft(mapOf(field to "identity", "password" to "secret"))
            assertTrue(accepted.beginPasswordEntry(-1, false, false, 18, true) != null)
        }
    }

    @Test fun requestHandsOffAllPasswordColumnsOnceAndParsesTagsWithoutDeduplication() {
        for (creating in listOf(true, false)) {
            val controller = controller(creating)
            val request = checkNotNull(controller.beginPasswordEntry(4294967296L, true, true, 18, true))
            assertEquals(creating, request.creating)
            assertEquals(4294967296L, request.entryIndex)
            assertEquals(listOf("a", "b", "a", "c"), request.tags)
            assertEquals("brand", request.thumbnail)
            assertFalse(request.toString().contains("password-secret"))
            assertFalse(controller.draftSnapshot().containsKey("password"))
            assertFalse(controller.draftSnapshot().keys.any { it.startsWith("pwColVal:") })
            val fields = checkNotNull(request.takeFields())
            assertEquals("password-secret", fields["password"])
            assertEquals("foreign-secret", fields["pwColVal:0"])
            assertEquals("private note", fields["note"])
            assertFalse(fields.containsKey("not-a-field"))
            assertEquals(null, request.takeFields())
            assertTrue(controller.withSubmissionState(PortableSurfaceState(controller.navigation.key, "", emptyList())).busy)
            assertFalse(controller.change("password", "new", true, false).accepted)
            assertEquals(null, controller.beginPasswordEntry(0, true, true, 18, true))
            assertEquals(null, controller.beginPreferences(18, true, true))
        }
    }

    @Test fun editsRequireRevealedCurrentEntryButAllowBlankPasswordAndArchiveDrafts() {
        assertEquals(null, controller(false).beginPasswordEntry(-1, true, true, 18, true))
        assertEquals(null, controller(false).beginPasswordEntry(0, false, true, 18, true))
        val hidden = controller(false)
        assertEquals(null, hidden.beginPasswordEntry(0, true, false, 18, true))
        assertEquals("The entry or session changed. Close and reopen the editor.", hidden.submitError)
        assertFalse(hidden.draftSnapshot().containsKey("password"))
        val archive = controller(false)
        archive.replaceDraft(mapOf("issuer" to "Archive", "label" to "Renamed", "password" to ""))
        val request = checkNotNull(archive.beginPasswordEntry(0, true, true, 18, true))
        assertEquals("", request.takeFields()?.get("password"))
        assertEquals(null, controller(true).beginPasswordEntry(-1, false, false, 19, true))
        assertEquals(null, controller(true).beginPasswordEntry(-1, false, false, 18, false))
        val wrong = controller(true)
        wrong.open("editor", 18, true)
        assertEquals(null, wrong.beginPasswordEntry(0, true, true, 18, true))
    }

    @Test fun failuresRetryAndSuccessAreOwnedByTheCommonController() {
        for (creating in listOf(true, false)) {
            val controller = controller(creating)
            val request = checkNotNull(controller.beginPasswordEntry(0, true, true, 18, true))
            val failed = controller.completePasswordEntry(request, "failed", "Disk refused write.", 18, true)
            assertTrue(failed.accepted)
            assertFalse(failed.closeSurface)
            assertEquals("Disk refused write.", failed.message)
            assertEquals(null, request.takeFields())
            assertFalse(controller.submitting)
            if (creating) {
                assertEquals(null, controller.beginPasswordEntry(-1, false, false, 18, true))
                controller.change("password", "retry-secret", true, false)
            }
            val retry = checkNotNull(controller.beginPasswordEntry(0, true, true, 18, true))
            assertFalse(controller.completePasswordEntry(request, "saved", null, 18, true).accepted)
            assertTrue(controller.submitting)
            val success = controller.completePasswordEntry(retry, "saved", null, 18, true)
            assertTrue(success.accepted)
            assertTrue(success.closeSurface)
            assertEquals(if (creating) "Password added." else "Password entry updated.", success.message)
            assertTrue(controller.draftSnapshot().isEmpty())
            assertEquals(null, retry.takeFields())
            assertEquals("", controller.navigation.key)
        }
        val invalid = controller(false)
        val request = checkNotNull(invalid.beginPasswordEntry(0, true, true, 18, true))
        assertEquals("The password entry could not be updated. A password cannot be empty.",
            invalid.completePasswordEntry(request, "invalid", null, 18, true).message)
    }

    @Test fun cancellationAndLateResultsReleaseSnapshotAndCannotCloseNewForm() {
        for (creating in listOf(true, false)) for (transition in listOf("close", "open", "draft", "session", "locked")) {
            val controller = controller(creating)
            val request = checkNotNull(controller.beginPasswordEntry(0, true, true, 18, true))
            when (transition) {
                "close" -> controller.close()
                "open" -> controller.open("editor", 18, false)
                "draft" -> controller.replaceDraft(mapOf("label" to "new"))
            }
            if (transition in listOf("close", "open", "draft")) assertEquals(null, request.takeFields())
            val before = controller.draftSnapshot()
            val completion = controller.completePasswordEntry(request, "saved", null,
                if (transition == "session") 19 else 18, transition != "locked")
            assertFalse(completion.accepted)
            assertFalse(completion.closeSurface)
            assertEquals(null, request.takeFields())
            assertEquals(before, controller.draftSnapshot())
            assertFalse(controller.submitting)
        }
    }
}
