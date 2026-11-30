package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableSurfaceState
import com.fairuniversal.offlineotp.ui.portable.PortableVaultController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultFileImportSubmissionTest {
    private val operations = listOf("fairEmailImport", "thunderbirdConfirm", "passwordImportChoice")
    private fun controller(operation: String): PortableVaultController = PortableVaultController().also {
        it.open(operation, 20, false)
        it.replaceDraft(mapOf("password" to "import-secret", "passwordImportMode" to "archive", "previewCount" to "3"))
        prepare(it)
    }
    private fun prepare(controller: PortableVaultController) {
        controller.bindFileImportSource("file-A", if (controller.navigation.key == "thunderbirdConfirm") 3 else -1)
        if (controller.navigation.key in listOf("fairEmailImport", "passwordImportChoice")) {
            val preview = checkNotNull(controller.beginFilePreview("file-A", true, 20, true))
            preview.takePassword()
            assertTrue(controller.completeFilePreview(preview, 3, null, "file-A", 20, true).accepted)
        }
    }

    @Test fun importsRejectMissingDataWrongSessionsAndWrongForms() {
        for (operation in operations) {
            val controller = controller(operation)
            assertEquals(null, controller.beginFileImport(21, true, true, "file-A"))
            assertEquals(null, controller.beginFileImport(20, false, true, "file-A"))
            assertEquals(null, controller.beginFileImport(20, true, false, "file-A"))
            assertFalse(controller.submitting)
            assertTrue(controller.submitError.isNotEmpty())
        }
        assertEquals(null, controller("editor").beginFileImport(20, true, true, "file-A"))
    }

    @Test fun fairEmailCredentialIsOneUseAndNeverRetainedInBusyDraft() {
        val controller = controller("fairEmailImport")
        val request = checkNotNull(controller.beginFileImport(20, true, true, "file-A"))
        assertFalse(controller.draftSnapshot().containsKey("password"))
        assertEquals("import-secret", request.takePassword())
        assertEquals(null, request.takePassword())
        assertFalse(request.toString().contains("import-secret"))
        assertTrue(controller.withSubmissionState(PortableSurfaceState("fairEmailImport", "", emptyList())).busy)
        assertFalse(controller.change("password", "new", true, false).accepted)
        assertEquals(null, controller.beginFileImport(20, true, true, "file-A"))
        assertEquals(null, controller.beginPreferences(20, true, true))
        val empty = controller("fairEmailImport")
        empty.replaceDraft(mapOf("password" to ""))
        prepare(empty)
        assertEquals(null, checkNotNull(empty.beginFileImport(20, true, true, "file-A")).takePassword())
    }

    @Test fun browserModeDefaultsToIndividualAndArchivesRequireExplicitChoice() {
        for (raw in listOf("", "archive", "ARCHIVE", "individual", "unknown")) {
            val controller = controller("passwordImportChoice")
            assertTrue(controller.change("passwordImportMode", raw, true, false).accepted)
            prepare(controller)
            val request = checkNotNull(controller.beginFileImport(20, true, true, "file-A"))
            assertEquals(raw == "archive", request.archive)
            assertEquals("passwords.csv", request.filename)
            assertEquals(null, request.takePassword())
        }
    }

    @Test fun importedCountsDetermineSummaryAndOnlySuccessClosesAndClears() {
        for (operation in operations) for (count in listOf(0L, 1L, 3L)) {
            val controller = controller(operation)
            val request = checkNotNull(controller.beginFileImport(20, true, true, "file-A"))
            val completion = controller.completeFileImport(request, true, count, null, 20, true)
            assertTrue(completion.accepted)
            assertTrue(completion.closeSurface)
            assertEquals(when (count) {
                0L -> "The backup had no entries the vault does not already hold."
                1L -> "Merged 1 new entry into the vault"
                else -> "Merged 3 new entries into the vault"
            }, completion.message)
            assertEquals(null, request.takePassword())
            assertTrue(controller.draftSnapshot().isEmpty())
            assertEquals("", controller.navigation.key)
            assertFalse(controller.completeFileImport(request, true, count, null, 20, true).accepted)
        }
    }

    @Test fun failuresRetainFileFlowButReleaseCredentialsAndAllowRetry() {
        val fallbacks = mapOf("fairEmailImport" to "The FairEmail backup could not be read.",
            "thunderbirdConfirm" to "That file is not a valid Thunderbird CSV export.",
            "passwordImportChoice" to "That password file could not be imported.")
        for (operation in operations) {
            val controller = controller(operation)
            val request = checkNotNull(controller.beginFileImport(20, true, true, "file-A"))
            val failure = controller.completeFileImport(request, false, 0, "Import could not be committed.", 20, true)
            assertTrue(failure.accepted)
            assertFalse(failure.closeSurface)
            assertEquals("Import could not be committed.", failure.message)
            assertEquals(null, request.takePassword())
            if (operation == "fairEmailImport") assertFalse(controller.draftSnapshot().containsKey("previewCount"))
            assertFalse(controller.submitting)
            assertEquals(operation, controller.navigation.key)
            if (operation != "thunderbirdConfirm") prepare(controller)
            val retry = checkNotNull(controller.beginFileImport(20, true, true, "file-A"))
            assertFalse(controller.completeFileImport(request, true, 1, null, 20, true).accepted)
            assertTrue(controller.submitting)
            assertEquals(fallbacks[operation], controller.completeFileImport(retry, true, -1, null, 20, true).message)
        }
    }

    @Test fun cancellationAndForeignResultsCannotCloseNewFlowOrRetainPasswords() {
        for (operation in operations) for (transition in listOf("close", "open", "draft", "session", "locked")) {
            val controller = controller(operation)
            val request = checkNotNull(controller.beginFileImport(20, true, true, "file-A"))
            when (transition) {
                "close" -> controller.close()
                "open" -> controller.open("editor", 20, false)
                "draft" -> controller.replaceDraft(mapOf("label" to "new"))
            }
            if (transition in listOf("close", "open", "draft")) assertEquals(null, request.takePassword())
            val before = controller.draftSnapshot()
            val completion = controller.completeFileImport(request, true, 1, null,
                if (transition == "session") 21 else 20, transition != "locked")
            assertFalse(completion.accepted)
            assertFalse(completion.closeSurface)
            assertEquals(null, request.takePassword())
            assertEquals(before, controller.draftSnapshot())
            assertFalse(controller.submitting)
        }
        val first = controller("fairEmailImport")
        val second = controller("fairEmailImport")
        val foreign = checkNotNull(first.beginFileImport(20, true, true, "file-A"))
        val local = checkNotNull(second.beginFileImport(20, true, true, "file-A"))
        assertFalse(second.completeFileImport(foreign, true, 1, null, 20, true).accepted)
        assertEquals("import-secret", local.takePassword())
        assertTrue(second.submitting)
    }
}
