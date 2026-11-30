package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableSurfaceNavigation
import com.fairuniversal.offlineotp.ui.portable.PortableVaultController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PortableSurfaceNavigationTest {
    private fun exportController(password: String = "export-secret", confirmation: String = password): PortableVaultController =
        PortableVaultController().also {
            it.open("backupExportDialog", 8, false)
            it.replaceDraft(mapOf("backupPassword" to password, "backupConfirm" to confirmation, "public" to "keep"))
        }

    @Test fun exportValidatesCredentialsBeforeCreatingSingleUseRequest() {
        val blank = exportController("")
        assertEquals(null, blank.beginBackupExport(8, true))
        assertEquals("Enter a backup password first.", blank.submitError)
        val mismatch = exportController("first", "second")
        assertEquals(null, mismatch.beginBackupExport(8, true))
        assertEquals("The backup passwords do not match.", mismatch.submitError)
        assertFalse(mismatch.submitting)
        val controller = exportController()
        val request = checkNotNull(controller.beginBackupExport(8, true))
        assertEquals(mapOf("public" to "keep"), controller.draftSnapshot())
        assertTrue(controller.backupExportSurface().busy)
        assertFalse(request.toString().contains("export-secret"))
        assertEquals("export-secret", request.takePassword())
        assertEquals(null, request.takePassword())
        assertFalse(controller.change("backupPassword", "changed", true, false).accepted)
        assertEquals(null, controller.beginBackupExport(8, true))
        assertEquals(null, controller.beginBiometric(8, true))
    }

    @Test fun exportFailureRequiresFreshCredentialsAndSuccessPermitsFileHandoff() {
        val controller = exportController()
        val request = checkNotNull(controller.beginBackupExport(8, true))
        val failed = controller.completeBackupExport(request, false, "Could not encrypt backup.", 8, true)
        assertTrue(failed.accepted)
        assertFalse(failed.closeSurface)
        assertEquals(failed.message, controller.backupExportSurface().message)
        assertEquals(null, request.takePassword())
        assertFalse(controller.submitting)
        assertEquals(null, controller.beginBackupExport(8, true))
        controller.change("backupPassword", "retry", true, false)
        controller.change("backupConfirm", "retry", true, false)
        assertEquals("", controller.submitError)
        val retry = checkNotNull(controller.beginBackupExport(8, true))
        assertFalse(controller.completeBackupExport(request, true, null, 8, true).accepted)
        assertTrue(controller.submitting)
        val success = controller.completeBackupExport(retry, true, null, 8, true)
        assertTrue(success.accepted)
        assertTrue(success.closeSurface)
        assertEquals("", success.message) // Generated does not mean the user saved the file.
        assertEquals(null, retry.takePassword())
        assertTrue(controller.draftSnapshot().isEmpty())
        assertEquals("", controller.navigation.key)
        assertFalse(controller.completeBackupExport(retry, true, null, 8, true).accepted)
        val fallback = exportController()
        val fallbackRequest = checkNotNull(fallback.beginBackupExport(8, true))
        assertEquals("The backup could not be written.", fallback.completeBackupExport(fallbackRequest, false, null, 8, true).message)
    }

    @Test fun exportAdmissionAndCancellationNeverPermitStaleFileHandoff() {
        assertEquals(null, exportController().beginBackupExport(9, true))
        assertEquals(null, exportController().beginBackupExport(8, false))
        for (transition in listOf("open", "close", "draft", "session", "locked")) {
            val controller = exportController()
            val request = checkNotNull(controller.beginBackupExport(8, true))
            when (transition) {
                "open" -> controller.open("editor", 8, false)
                "close" -> controller.close()
                "draft" -> controller.replaceDraft(mapOf("public" to "new"))
            }
            if (transition in listOf("open", "close", "draft")) assertEquals(null, request.takePassword())
            val before = controller.draftSnapshot()
            val completed = controller.completeBackupExport(request, true, null,
                if (transition == "session") 9 else 8, transition != "locked")
            assertFalse(completed.accepted)
            assertFalse(completed.closeSurface)
            assertEquals(null, request.takePassword())
            assertEquals(before, controller.draftSnapshot())
            assertFalse(controller.submitting)
        }
        val wrongForm = exportController()
        wrongForm.open("editor", 8, true)
        assertEquals(null, wrongForm.beginBackupExport(8, true))
    }

    @Test fun singlePendingSlotRejectsForeignResultsWithoutDiscardingActiveSecrets() {
        val first = exportController()
        val second = exportController("second-secret")
        val firstRequest = checkNotNull(first.beginBackupExport(8, true))
        val secondRequest = checkNotNull(second.beginBackupExport(8, true))
        assertFalse(second.completeBackupExport(firstRequest, true, null, 8, true).accepted)
        assertTrue(second.submitting)
        assertEquals("second-secret", secondRequest.takePassword())
        assertEquals("export-secret", firstRequest.takePassword())
        second.close()
        val biometric = biometricController()
        val biometricRequest = checkNotNull(biometric.beginBiometric(7, true))
        biometric.open("backupExportDialog", 7, true)
        assertEquals(null, biometricRequest.takePassword())
        assertFalse(biometric.completeBiometric(biometricRequest, true, null, 7, true).accepted)
    }

    private fun artworkController(): PortableVaultController = PortableVaultController().also {
        it.open("thumbnailEdit", 6, false)
        it.replaceDraft(mapOf("thumbnail" to "brand"))
    }

    @Test fun artworkChecksCatalogAndAllowsExplicitDefaultReset() {
        val controller = artworkController()
        val unknown = controller.beginArtwork(2, true, listOf("other"), 6, true)
        assertEquals(null, unknown.request)
        assertFalse(unknown.closeSurface)
        assertEquals("Unknown brand logo name.", unknown.message)
        assertFalse(controller.submitting)
        controller.change("thumbnail", "", true, false)
        val request = checkNotNull(controller.beginArtwork(2, true, emptyList(), 6, true).request)
        assertEquals(2L, request.entryIndex)
        assertEquals("", request.name)
        val absent = artworkController()
        absent.replaceDraft(emptyMap())
        assertEquals("", checkNotNull(absent.beginArtwork(0, true, emptyList(), 6, true).request).name)
    }

    @Test fun artworkAdmissionDismissesStaleSelectionAndRejectsWrongSessions() {
        for (index in listOf(-1L, 2L)) {
            val controller = artworkController()
            val rejected = controller.beginArtwork(index, false, listOf("brand"), 6, true)
            assertEquals(null, rejected.request)
            assertTrue(rejected.closeSurface)
            assertEquals("The entry changed. Close and reopen the artwork picker.", rejected.message)
            assertEquals("thumbnailEdit", controller.navigation.key)
        }
        assertEquals(null, artworkController().beginArtwork(0, true, listOf("brand"), 7, true).request)
        assertEquals(null, artworkController().beginArtwork(0, true, listOf("brand"), 6, false).request)
        val controller = artworkController()
        controller.open("editor", 6, true)
        assertEquals(null, controller.beginArtwork(0, true, listOf("brand"), 6, true).request)
    }

    @Test fun artworkOwnsBusyFailureRetryAndSuccess() {
        val controller = artworkController()
        val request = checkNotNull(controller.beginArtwork(0, true, listOf("brand"), 6, true).request)
        assertEquals("brand", request.name)
        assertTrue(controller.artworkSurface("old", "default", listOf("brand")).busy)
        assertFalse(controller.change("thumbnail", "other", true, false).accepted)
        assertEquals(null, controller.beginArtwork(0, true, listOf("brand"), 6, true).request)
        assertEquals(null, controller.beginDelete(0, true, 6, true).request)
        val failed = controller.completeArtwork(request, false, "Could not commit artwork.", 6, true)
        assertFalse(failed.closeSurface)
        assertTrue(failed.accepted)
        assertEquals(failed.message, controller.artworkSurface("old", "default", listOf("brand")).message)
        assertFalse(controller.submitting)
        assertEquals("brand", controller.draftSnapshot()["thumbnail"])
        controller.change("thumbnail", "", true, false)
        assertEquals("", controller.submitError)
        val retry = checkNotNull(controller.beginArtwork(0, true, emptyList(), 6, true).request)
        assertFalse(controller.completeArtwork(request, true, null, 6, true).accepted)
        val saved = controller.completeArtwork(retry, true, null, 6, true)
        assertTrue(saved.accepted)
        assertTrue(saved.closeSurface)
        assertEquals("Artwork updated.", saved.message)
        assertTrue(controller.draftSnapshot().isEmpty())
        assertEquals("", controller.navigation.key)
        assertFalse(controller.completeArtwork(retry, true, null, 6, true).accepted)
        val fallback = artworkController()
        val fallbackRequest = checkNotNull(fallback.beginArtwork(0, true, listOf("brand"), 6, true).request)
        assertEquals("The artwork could not be saved.", fallback.completeArtwork(fallbackRequest, false, null, 6, true).message)
    }

    @Test fun artworkLateResultsCannotChangeNewFormsOrSessions() {
        for (transition in listOf("close", "open", "draft", "session", "locked")) {
            val controller = artworkController()
            val request = checkNotNull(controller.beginArtwork(0, true, listOf("brand"), 6, true).request)
            when (transition) {
                "close" -> controller.close()
                "open" -> controller.open("editor", 6, false)
                "draft" -> controller.replaceDraft(mapOf("label" to "new"))
            }
            val before = controller.draftSnapshot()
            assertFalse(controller.completeArtwork(request, true, null,
                if (transition == "session") 7 else 6, transition != "locked").accepted)
            assertEquals(before, controller.draftSnapshot())
            assertFalse(controller.submitting)
        }
    }

    private fun deleteController(): PortableVaultController = PortableVaultController().also {
        it.open("delete", 5, false)
        it.replaceDraft(mapOf("temporary" to "discard on success"))
    }

    @Test fun deletionRejectsMissingAndStaleSelectionBeforeRequestCreation() {
        val controller = deleteController()
        val missing = controller.beginDelete(-1, false, 5, true)
        assertEquals(null, missing.request)
        assertEquals("The entry could not be removed.", missing.message)
        assertFalse(missing.closeSurface)
        val stale = controller.beginDelete(3, false, 5, true)
        assertEquals(null, stale.request)
        assertEquals("The entry changed. Close and reopen delete confirmation.", stale.message)
        assertTrue(stale.closeSurface)
        assertFalse(controller.submitting)
        // Cleanup must execute before the host publishes dismissal.
        assertEquals("delete", controller.navigation.key)
        assertEquals(null, deleteController().beginDelete(3, true, 6, true).request)
        assertEquals(null, deleteController().beginDelete(3, true, 5, false).request)
        controller.open("editor", 5, true)
        assertEquals(null, controller.beginDelete(3, true, 5, true).request)
    }

    @Test fun deletionOwnsBusyFailureRetryAndSuccessCleanup() {
        val controller = deleteController()
        val request = checkNotNull(controller.beginDelete(3, true, 5, true).request)
        assertEquals(3L, request.entryIndex)
        assertTrue(controller.deleteSurface("Account", "").busy)
        assertEquals(null, controller.beginDelete(3, true, 5, true).request)
        assertEquals(null, controller.beginTags(3, true, 5, true))
        val failed = controller.completeDelete(request, false, "Storage is unavailable.", 5, true)
        assertTrue(failed.accepted)
        assertFalse(failed.closeSurface)
        assertEquals("Storage is unavailable.", controller.deleteSurface("Account", "").message)
        assertFalse(controller.submitting)
        val retry = checkNotNull(controller.beginDelete(3, true, 5, true).request)
        assertFalse(controller.completeDelete(request, true, null, 5, true).accepted)
        val saved = controller.completeDelete(retry, true, null, 5, true)
        assertTrue(saved.accepted)
        assertTrue(saved.closeSurface)
        assertEquals("Entry removed.", saved.message)
        assertEquals("", controller.navigation.key)
        assertTrue(controller.draftSnapshot().isEmpty())
        assertFalse(controller.completeDelete(retry, true, null, 5, true).accepted)
        val fallback = deleteController()
        val failedRequest = checkNotNull(fallback.beginDelete(0, true, 5, true).request)
        assertEquals("The entry could not be removed.", fallback.completeDelete(failedRequest, false, null, 5, true).message)
    }

    @Test fun deletionLateResultsCannotAffectNewFormsOrSessions() {
        for (transition in listOf("open", "close", "draft", "session", "locked")) {
            val controller = deleteController()
            val request = checkNotNull(controller.beginDelete(1, true, 5, true).request)
            when (transition) {
                "open" -> controller.open("editor", 5, false)
                "close" -> controller.close()
                "draft" -> controller.replaceDraft(mapOf("label" to "new form"))
            }
            val before = controller.draftSnapshot()
            assertFalse(controller.completeDelete(request, true, null,
                if (transition == "session") 6 else 5, transition != "locked").accepted)
            assertEquals(before, controller.draftSnapshot())
            assertFalse(controller.submitting)
        }
    }

    private fun tagsController(): PortableVaultController = PortableVaultController().also {
        it.open("tagEdit", 4, false)
        it.replaceDraft(mapOf("tags" to "work, personal\nwork\r\nother\u2028last"))
    }

    @Test fun tagsSubmissionParsesAllNewlinesAndLeavesNormalizationToDomain() {
        val controller = tagsController()
        val request = checkNotNull(controller.beginTags(42, true, 4, true))
        assertEquals(42L, request.entryIndex)
        assertEquals(listOf("work", " personal", "work", "other", "last"), request.tags)
        assertFalse(request.toString().contains("personal"))
        assertTrue(controller.tagsSurface(emptyList()).busy)
        assertEquals(null, controller.beginTags(42, true, 4, true))
        assertEquals(null, controller.beginBiometric(4, true))
        assertFalse(controller.change("tags", "changed", true, false).accepted)
        val empty = tagsController()
        empty.replaceDraft(mapOf("tags" to ",\n\r\u000B\u000C\u0085\u2028\u2029"))
        assertTrue(checkNotNull(empty.beginTags(0, true, 4, true)).tags.isEmpty())
    }

    @Test fun tagsAdmissionRejectsStaleSelectionAndMissingDraftBeforeRequest() {
        for (index in listOf(-1L, -10L)) {
            val controller = tagsController()
            assertEquals(null, controller.beginTags(index, true, 4, true))
            assertEquals("The entry changed or no tags were entered.", controller.submitError)
            assertFalse(controller.submitting)
        }
        assertEquals(null, tagsController().beginTags(0, false, 4, true))
        assertEquals(null, tagsController().beginTags(0, true, 5, true))
        assertEquals(null, tagsController().beginTags(0, true, 4, false))
        val controller = tagsController()
        controller.replaceDraft(emptyMap())
        assertEquals(null, controller.beginTags(0, true, 4, true))
        controller.open("editor", 4, true)
        assertEquals(null, controller.beginTags(0, true, 4, true))
    }

    @Test fun tagsFailureRetryAndSuccessAreOwnedByController() {
        val controller = tagsController()
        val request = checkNotNull(controller.beginTags(0, true, 4, true))
        val failure = controller.completeTags(request, false, "Use at most 32 tags.", 4, true)
        assertTrue(failure.accepted)
        assertFalse(failure.closeSurface)
        assertEquals(failure.message, controller.tagsSurface(emptyList()).message)
        assertFalse(controller.submitting)
        assertTrue(controller.draftSnapshot().containsKey("tags"))
        controller.change("tags", "corrected", true, false)
        assertEquals("", controller.submitError)
        val retry = checkNotNull(controller.beginTags(0, true, 4, true))
        assertFalse(controller.completeTags(request, true, null, 4, true).accepted)
        val success = controller.completeTags(retry, true, null, 4, true)
        assertTrue(success.accepted)
        assertTrue(success.closeSurface)
        assertEquals("Tags updated.", success.message)
        assertTrue(controller.draftSnapshot().isEmpty())
        assertEquals("", controller.navigation.key)
        assertFalse(controller.completeTags(retry, true, null, 4, true).accepted)
        val fallback = tagsController()
        val failed = checkNotNull(fallback.beginTags(0, true, 4, true))
        assertEquals("The tags could not be saved.", fallback.completeTags(failed, false, null, 4, true).message)
    }

    @Test fun tagsCompletionCannotCloseAnotherFormOrNewSession() {
        for (transition in listOf("open", "close", "draft", "session", "locked")) {
            val controller = tagsController()
            val request = checkNotNull(controller.beginTags(0, true, 4, true))
            when (transition) {
                "open" -> controller.open("editor", 4, false)
                "close" -> controller.close()
                "draft" -> controller.replaceDraft(mapOf("label" to "new"))
            }
            val before = controller.draftSnapshot()
            assertFalse(controller.completeTags(request, true, null,
                if (transition == "session") 5 else 4, transition != "locked").accepted)
            assertEquals(before, controller.draftSnapshot())
            assertFalse(controller.submitting)
        }
    }

    private fun biometricController(): PortableVaultController = PortableVaultController().also {
        it.open("biometricEnable", 7, false)
        it.replaceDraft(mapOf("password" to "test-password", "label" to "public"))
    }

    @Test fun biometricHandoffIsSingleUseRedactedAndNotInRenderedDraft() {
        val controller = biometricController()
        val request = checkNotNull(controller.beginBiometric(7, true))
        assertFalse(controller.draftSnapshot().containsKey("password"))
        assertEquals("public", controller.draftSnapshot()["label"])
        assertTrue(controller.biometricSurface().busy)
        assertEquals("", controller.biometricSurface().sections.single().rows.single().value)
        assertFalse(request.toString().contains("test-password"))
        assertEquals("test-password", request.takePassword())
        assertEquals(null, request.takePassword())
        assertEquals(null, controller.beginBiometric(7, true))
        assertEquals(null, controller.beginAutoLock(true, 7, true))
        assertFalse(controller.change("password", "replacement", true, false).accepted)
    }

    @Test fun biometricFailureRequiresReentryAndSuccessClosesAndClears() {
        val controller = biometricController()
        val request = checkNotNull(controller.beginBiometric(7, true))
        val failed = controller.completeBiometric(request, false, "Password verification failed.", 7, true)
        assertTrue(failed.accepted)
        assertFalse(failed.closeSurface)
        assertEquals("Password verification failed.", controller.biometricSurface().message)
        assertEquals(null, request.takePassword())
        assertFalse(controller.submitting)
        assertEquals(null, controller.beginBiometric(7, true))
        assertEquals("Quick unlock could not be enabled.", controller.submitError)
        controller.change("password", "retry-password", true, false)
        assertEquals("", controller.submitError)
        val retry = checkNotNull(controller.beginBiometric(7, true))
        assertFalse(controller.completeBiometric(request, true, null, 7, true).accepted)
        val saved = controller.completeBiometric(retry, true, null, 7, true)
        assertTrue(saved.accepted)
        assertTrue(saved.closeSurface)
        assertEquals("Quick unlock enabled.", saved.message)
        assertEquals(null, retry.takePassword())
        assertEquals("", controller.navigation.key)
        assertTrue(controller.draftSnapshot().isEmpty())
        assertFalse(controller.completeBiometric(retry, true, null, 7, true).accepted)
    }

    @Test fun biometricCancellationAndLateResultsReleaseCredentialReferences() {
        for (transition in listOf("close", "open", "replace", "session", "locked")) {
            val controller = biometricController()
            val request = checkNotNull(controller.beginBiometric(7, true))
            when (transition) {
                "close" -> controller.close()
                "open" -> controller.open("editor", 7, false)
                "replace" -> controller.replaceDraft(mapOf("label" to "new draft"))
            }
            if (transition in listOf("close", "open", "replace")) assertEquals(null, request.takePassword())
            val draft = controller.draftSnapshot()
            val completion = controller.completeBiometric(request, true, null,
                if (transition == "session") 8 else 7, transition != "locked")
            assertFalse(completion.accepted)
            assertEquals(null, request.takePassword())
            assertEquals(draft, controller.draftSnapshot())
            assertFalse(controller.submitting)
        }
    }

    @Test fun biometricAdmissionKeepsCredentialUntilAnAuthorizedRequestAndPreservesServiceErrors() {
        val controller = biometricController()
        assertEquals(null, controller.beginBiometric(8, true))
        assertEquals(null, controller.beginBiometric(7, false))
        assertEquals("test-password", controller.draftSnapshot()["password"])
        controller.open("editor", 7, true)
        assertEquals(null, controller.beginBiometric(7, true))
        controller.open("biometricEnable", 7, true)
        controller.replaceDraft(mapOf("password" to ""))
        val request = checkNotNull(controller.beginBiometric(7, true))
        assertEquals("", request.takePassword())
        assertEquals("Quick unlock could not be enabled.", controller.completeBiometric(request, false, null, 7, true).message)
    }

    private fun autoLockController(seconds: String = "60"): PortableVaultController = PortableVaultController().also {
        it.open("autoLock", 10, false)
        it.replaceDraft(mapOf("seconds" to seconds))
    }

    @Test fun autoLockSubmitValidatesWholeFormBeforeCreatingRequest() {
        for (raw in listOf("", "abc", "-1", "9223372036854775808")) {
            val controller = autoLockController(raw)
            assertEquals(null, controller.beginAutoLock(true, 10, true))
            assertEquals("Enter a delay of zero or more seconds.", controller.submitError)
            assertFalse(controller.submitting)
        }
        val tooLarge = autoLockController("2147483648")
        assertEquals(null, tooLarge.beginAutoLock(true, 10, true))
        assertEquals("Choose a valid auto-lock delay.", tooLarge.submitError)
        val invalidPolicy = autoLockController()
        invalidPolicy.change("relockOnBackground", "yes", true, false)
        assertEquals(null, invalidPolicy.beginAutoLock(false, 10, true))
        assertEquals("Choose a valid background lock policy.", invalidPolicy.submitError)
        for (raw in listOf("0", "2147483647")) {
            val controller = autoLockController(raw)
            val request = checkNotNull(controller.beginAutoLock(true, 10, true))
            assertEquals(raw.toLong(), request.seconds)
            assertTrue(request.relockOnBackground)
        }
    }

    @Test fun autoLockSubmitOwnsBusyFailureRetryAndSuccessCleanup() {
        val controller = autoLockController()
        val request = checkNotNull(controller.beginAutoLock(false, 10, true))
        assertFalse(request.relockOnBackground)
        assertTrue(controller.autoLockSurface(30, true).busy)
        assertEquals(null, controller.beginAutoLock(true, 10, true))
        assertFalse(controller.change("seconds", "90", true, false).accepted)
        val failure = controller.completeAutoLock(request, "failed", 10, true)
        assertTrue(failure.accepted)
        assertFalse(failure.closeSurface)
        assertFalse(controller.submitting)
        assertEquals("60", controller.draftSnapshot()["seconds"])
        assertEquals(failure.message, controller.autoLockSurface(30, true).message)
        controller.change("seconds", "90", true, false)
        assertEquals("", controller.submitError)
        val retry = checkNotNull(controller.beginAutoLock(true, 10, true))
        assertFalse(controller.completeAutoLock(request, "saved", 10, true).accepted)
        val saved = controller.completeAutoLock(retry, "saved", 10, true)
        assertTrue(saved.accepted)
        assertTrue(saved.closeSurface)
        assertEquals("Auto-lock settings updated.", saved.message)
        assertTrue(controller.draftSnapshot().isEmpty())
        assertEquals("", controller.navigation.key)
        assertFalse(controller.completeAutoLock(retry, "saved", 10, true).accepted)
    }

    @Test fun autoLockPortRejectionKeepsDraftAndUnknownResultsNeverBecomeSuccess() {
        for (outcome in listOf("invalid", "unexpected")) {
            val controller = autoLockController()
            controller.change("relockOnBackground", "false", true, false)
            val request = checkNotNull(controller.beginAutoLock(true, 10, true))
            assertFalse(request.relockOnBackground)
            val completion = controller.completeAutoLock(request, outcome, 10, true)
            assertTrue(completion.accepted)
            assertFalse(completion.closeSurface)
            assertEquals("autoLock", controller.navigation.key)
            assertEquals("60", controller.draftSnapshot()["seconds"])
            assertFalse(controller.submitting)
            assertEquals(if (outcome == "invalid") "Choose a valid auto-lock delay."
                else "The auto-lock settings could not be saved. The previous lock policy is still active.", completion.message)
        }
        val missing = PortableVaultController()
        missing.open("autoLock", 10, false)
        assertEquals(null, missing.beginAutoLock(true, 10, true))
    }

    @Test fun autoLockLateResultsCannotOverwriteNewFormsOrSessions() {
        for (transition in listOf("close", "open", "draft", "session", "locked")) {
            val controller = autoLockController()
            val request = checkNotNull(controller.beginAutoLock(true, 10, true))
            when (transition) {
                "close" -> controller.close()
                "open" -> controller.open("editor", 10, false)
                "draft" -> controller.replaceDraft(mapOf("seconds" to "120"))
            }
            val before = controller.draftSnapshot()
            assertFalse(controller.completeAutoLock(request, "saved", if (transition == "session") 11 else 10,
                transition != "locked").accepted)
            assertEquals(before, controller.draftSnapshot())
            assertFalse(controller.submitting)
        }
        assertEquals(null, autoLockController().beginAutoLock(true, 11, true))
        assertEquals(null, autoLockController().beginAutoLock(true, 10, false))
        val controller = autoLockController()
        controller.open("editor", 10, true)
        assertEquals(null, controller.beginAutoLock(true, 10, true))
    }

    @Test fun controllerOwnsDraftAndSnapshotsCannotMutateItsValues() {
        val controller = PortableVaultController()
        val seed = mutableMapOf("password" to "first", "label" to "account")
        controller.replaceDraft(seed)
        seed["password"] = "outside"
        assertEquals("first", controller.draftSnapshot()["password"])
        val snapshot = controller.draftSnapshot().toMutableMap()
        snapshot.clear()
        assertEquals("account", controller.draftSnapshot()["label"])
        controller.open("editor", 1, true)
        controller.change("label", "updated", true, false)
        assertEquals("updated", controller.draftSnapshot()["label"])
        controller.change("label", "rejected", false, false)
        assertEquals("updated", controller.draftSnapshot()["label"])
    }

    @Test fun draftLifecyclePreservesOnlyExplicitTransitionsAndCloseReleasesEverything() {
        val controller = PortableVaultController()
        controller.replaceDraft(mapOf("secret" to "value"))
        controller.open("editor", 1, true)
        assertEquals("value", controller.draftSnapshot()["secret"])
        controller.open("restore", 2, false)
        assertTrue(controller.draftSnapshot().isEmpty())
        controller.change("password", "secret", true, false)
        controller.close()
        assertTrue(controller.draftSnapshot().isEmpty())
        assertEquals("", controller.navigation.key)
        controller.open("editor", 3, true)
        assertTrue(controller.draftSnapshot().isEmpty())
    }

    @Test fun backupModeChangesDropOnlyCredentialsAndSelectionsAreNotDraftValues() {
        val controller = PortableVaultController()
        controller.open("automaticBackup", 1, false)
        controller.replaceDraft(mapOf("automaticPassword" to "secret", "automaticConfirmation" to "secret", "minutes" to "15"))
        controller.change("automaticVaultCopy", "true", true, false)
        assertEquals(mapOf("minutes" to "15", "automaticVaultCopy" to "true"), controller.draftSnapshot())
        controller.open("linScpImport", 1, false)
        controller.change("linScpImportSelected", "1,2", true, false)
        assertTrue(controller.draftSnapshot().isEmpty())
    }

    @Test fun controllerRejectsInactiveReadOnlyAndBusyChanges() {
        val controller = PortableVaultController()
        controller.navigation.open("editor", 1)
        assertTrue(controller.change("label", "a", true, false).accepted)
        assertFalse(controller.change("label", "a", false, false).accepted)
        controller.navigation.open("details", 1)
        assertFalse(controller.change("label", "a", true, false).accepted)
        controller.navigation.open("hardwareSeedCopy", 1)
        assertFalse(controller.change("seed", "a", true, true).accepted)
        assertTrue(controller.change("seed", "a", true, false).accepted)
        controller.navigation.close()
        assertFalse(controller.change("label", "a", true, false).accepted)
    }

    @Test fun controllerInvalidatesBackupCredentialsOnlyForActiveModeChanges() {
        val controller = PortableVaultController()
        controller.navigation.open("automaticBackup", 9)
        assertTrue(controller.change("automaticVaultCopy", "false", true, false).invalidateCredentialWork)
        assertFalse(controller.change("automaticPassword", "secret", true, false).invalidateCredentialWork)
        assertFalse(controller.change("automaticVaultCopy", "false", false, false).invalidateCredentialWork)
        controller.navigation.open("editor", 9)
        assertFalse(controller.change("automaticVaultCopy", "false", true, false).invalidateCredentialWork)
    }

    @Test fun controllerRoutesSelectionWithoutRetainingDraftSecretsOrLosingWideIndices() {
        val controller = PortableVaultController()
        controller.navigation.open("linScpImport", 1)
        val selection = controller.change("linScpImportSelected", "1,1,invalid,4294967296,-2,", true, false)
        assertTrue(selection.accepted)
        assertTrue(selection.replacesSelection)
        assertEquals(listOf("1", "4294967296", "-2"), selection.selectedIndices)
        val cleared = controller.change("linScpSelectedIndices", "", true, false)
        assertTrue(cleared.replacesSelection)
        assertTrue(cleared.selectedIndices.isEmpty())
        val password = controller.change("password", "sensitive", true, false)
        assertFalse(password.replacesSelection)
        assertTrue(password.selectedIndices.isEmpty())
        controller.navigation.open("passwordEdit:stable-id", 2)
        assertTrue(controller.change("password", "", true, false).accepted)
    }

    @Test fun navigationOwnsKeyAndGenerationAndCloseResetsBoth() {
        val navigation = PortableSurfaceNavigation()
        assertEquals("", navigation.key)
        navigation.open("editor", 42)
        assertEquals("editor", navigation.key)
        assertEquals(42L, navigation.generation)
        navigation.open("editor", 43)
        assertEquals(43L, navigation.generation)
        navigation.close()
        assertEquals("", navigation.key)
        assertEquals(0L, navigation.generation)
    }

    @Test fun leavingRestoreAndBackupRequestsCleanupButReopeningDoesNot() {
        val navigation = PortableSurfaceNavigation()
        navigation.open("restore", 1)
        assertFalse(navigation.cleanup("restore", false).cancelRestore)
        assertTrue(navigation.cleanup("editor", false).cancelRestore)
        assertTrue(navigation.cleanup("", true).cancelRestore)
        navigation.open("automaticBackup", 1)
        assertFalse(navigation.cleanup("automaticBackup", false).clearBackupSecrets)
        assertTrue(navigation.cleanup("sort", false).clearBackupSecrets)
        assertTrue(navigation.cleanup("", true).clearBackupSecrets)
        // Preparing effects must not publish the destination before host cleanup completes.
        assertEquals("automaticBackup", navigation.key)
    }

    @Test fun everyHardwareSurfaceCancelsOnLeavingIncludingAnotherHardwareSurface() {
        val navigation = PortableSurfaceNavigation()
        for (key in listOf("hardwareOath", "hardwareEnroll", "hardwareRemove", "hardwareSeedCopy")) {
            navigation.open(key, 1)
            assertFalse(navigation.cleanup(key, false).cancelHardware)
            assertTrue(navigation.cleanup("sort", false).cancelHardware)
            assertTrue(navigation.cleanup("", true).cancelHardware)
            assertTrue(navigation.cleanup(if (key == "hardwareOath") "hardwareEnroll" else "hardwareOath", false).cancelHardware)
        }
    }

    @Test fun importBuffersSurviveFlowTransitionsButNotDismissal() {
        val navigation = PortableSurfaceNavigation()
        for (key in listOf("restore", "fairEmailImport", "passwordImportChoice", "thunderbirdConfirm", "prefsConfirm")) {
            navigation.open(key, 1)
            assertFalse(navigation.cleanup("next", false).clearPendingImport)
            assertTrue(navigation.cleanup("", true).clearPendingImport)
        }
        navigation.open("uriImport", 1)
        assertFalse(navigation.cleanup("next", false).cancelMigrationImport)
        assertTrue(navigation.cleanup("", true).cancelMigrationImport)
        navigation.open("linScpImport", 1)
        assertFalse(navigation.cleanup("next", false).clearLinScpImport)
        assertTrue(navigation.cleanup("", true).clearLinScpImport)
    }

    @Test fun ordinaryAndClosedSurfacesDoNotRequestUnrelatedCleanup() {
        val navigation = PortableSurfaceNavigation()
        for (key in listOf("", "sort", "editor", "unknown-future-form")) {
            navigation.open(key, 1)
            val cleanup = navigation.cleanup("", true)
            assertFalse(cleanup.cancelRestore)
            assertFalse(cleanup.clearBackupSecrets)
            assertFalse(cleanup.cancelHardware)
            assertFalse(cleanup.cancelMigrationImport)
            assertFalse(cleanup.clearLinScpImport)
            assertFalse(cleanup.clearPendingImport)
        }
    }
}
