package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableSurfaceState
import com.fairuniversal.offlineotp.ui.portable.PortableVaultController
import com.fairuniversal.offlineotp.ui.portable.VaultPreferenceSurfaces
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultPreferenceSubmissionTest {
    private val operations = listOf("cardLayout", "searchIncludes", "prefsExportConfirm", "prefsConfirm", "usedTokensNotice")
    private fun controller(operation: String): PortableVaultController = PortableVaultController().also {
        it.open(operation, 12, false)
        it.replaceDraft(mapOf("selectedIndices" to "issuer,tags", "layout" to "COMPACT"))
    }

    @Test fun everyFlowRejectsWrongSessionAndUnauthorizedSubmission() {
        for (operation in operations) {
            assertEquals(null, controller(operation).beginPreferences(13, true, true))
            assertEquals(null, controller(operation).beginPreferences(12, false, true))
        }
        assertEquals(null, controller("editor").beginPreferences(12, true, true))
    }

    @Test fun cardValidationRejectsMalformedWholeFormBeforeRequest() {
        val invalid = listOf("layout" to "UNKNOWN", "labelDisplay" to "", "tapSingle" to "OPEN",
            "tapDouble" to "copy", "showThumbnails" to "yes", "hideIssuer" to "TRUE",
            "labelSizeSp" to "11", "labelSizeSp" to "25", "thumbnailSizeDp" to "19",
            "thumbnailSizeDp" to "97", "tapToRevealTimeoutSeconds" to "4", "tapToRevealTimeoutSeconds" to "601",
            "tokenGroupSize" to "1", "tokenGroupSize" to "9223372036854775808", "labelSizeSp" to "-1")
        for ((field, raw) in invalid) {
            val controller = controller("cardLayout")
            controller.replaceDraft(mapOf("layout" to "FULL", field to raw))
            assertEquals(null, controller.beginPreferences(12, true, false))
            assertEquals("Choose valid card display settings.", controller.submitError)
            assertFalse(controller.submitting)
        }
    }

    @Test fun cardRequestsContainOnlyWhitelistedSettingsAndPreserveDefaultSentinels() {
        val surfaces = VaultPreferenceSurfaces()
        val full = mapOf("layout" to "FULL", "labelDisplay" to "SCROLL", "tapSingle" to "REVEAL", "tapDouble" to "COPY",
            "hideIssuer" to "true", "showPreviousToken" to "false", "showIndividualTimeouts" to "true",
            "showThumbnails" to "false", "highlightToken" to "true", "hideGlobalTimeout" to "false",
            "focusSearchOnStart" to "true", "labelSizeSp" to "24", "thumbnailSizeDp" to "96",
            "tapToRevealTimeoutSeconds" to "600", "tokenGroupSize" to "2")
        assertEquals(full, surfaces.cardChanges(full))
        for (field in listOf("labelSizeSp", "thumbnailSizeDp", "tapToRevealTimeoutSeconds", "tokenGroupSize")) {
            assertEquals(mapOf(field to "0"), surfaces.cardChanges(mapOf(field to "0")))
        }
        val controller = controller("cardLayout")
        controller.replaceDraft(full + ("password" to "not-a-setting"))
        val request = checkNotNull(controller.beginPreferences(12, true, false))
        assertEquals(full, request.values)
        assertTrue(request.selection.isEmpty())
        assertFalse(request.toString().contains("not-a-setting"))
        assertEquals(emptyMap<String, String>(), surfaces.cardChanges(emptyMap()))
    }

    @Test fun searchSelectionIsNormalizedAndUnknownOrEmptyChoicesCannotSubmit() {
        val controller = controller("searchIncludes")
        controller.replaceDraft(mapOf("selectedIndices" to " tags,ISSUER,unknown,tags "))
        val request = checkNotNull(controller.beginPreferences(12, true, false))
        assertEquals(listOf("TAGS", "ISSUER"), request.selection)
        assertTrue(request.values.isEmpty())
        val empty = controller("searchIncludes")
        empty.replaceDraft(mapOf("selectedIndices" to "unknown,"))
        assertEquals(null, empty.beginPreferences(12, true, false))
        assertEquals("Select at least one search field.", empty.submitError)
        assertFalse(empty.searchSurface(listOf("LABEL")).sections.single().rows.any { it.checked })
    }

    @Test fun importsRequireDataAndNoticeRemembersOnlyExplicitOptIn() {
        val controller = controller("prefsConfirm")
        assertEquals(null, controller.beginPreferences(12, true, false))
        assertEquals("That file is not an OfflineOTP preferences file this version can read.", controller.submitError)
        for (raw in listOf("false", "true", "TRUE", "")) {
            val notice = controller("usedTokensNotice")
            assertTrue(notice.change("dontShowAgain", raw, true, false).accepted)
            assertEquals(raw == "true", checkNotNull(notice.beginPreferences(12, true, false)).rememberNotice)
        }
    }

    @Test fun busyBlocksEveryFlowAndErrorsCanBeRetriedWithoutClosing() {
        for (operation in operations) {
            val controller = controller(operation)
            val request = checkNotNull(controller.beginPreferences(12, true, true))
            assertEquals(null, controller.beginPreferences(12, true, true))
            assertEquals(null, controller.beginAutoLock(false, 12, true))
            assertFalse(controller.change("layout", "FULL", true, false).accepted)
            assertTrue(controller.withSubmissionState(PortableSurfaceState(operation, "", emptyList())).busy)
            val failed = controller.completePreferences(request, "failed", 0, 12, true)
            assertTrue(failed.accepted)
            assertFalse(failed.closeSurface)
            assertFalse(failed.refreshDisplay)
            assertFalse(failed.clearImport)
            assertFalse(failed.offerExport)
            assertFalse(controller.submitting)
            assertTrue(failed.message.isNotEmpty())
            assertEquals(failed.message, controller.withSubmissionState(PortableSurfaceState(operation, "", emptyList())).message)
            assertTrue(controller.draftSnapshot().isNotEmpty())
            assertTrue(controller.beginPreferences(12, true, true) != null)
        }
    }

    @Test fun successfulCompletionsSelectOnlyTheRequiredEffectsAndClearDrafts() {
        for (operation in operations) {
            val controller = controller(operation)
            val request = checkNotNull(controller.beginPreferences(12, true, true))
            val completed = controller.completePreferences(request, "saved", 7, 12, true)
            assertTrue(completed.accepted)
            assertTrue(completed.closeSurface)
            assertEquals(operation in listOf("cardLayout", "prefsConfirm"), completed.refreshDisplay)
            assertEquals(operation == "prefsConfirm", completed.clearImport)
            assertEquals(operation == "prefsExportConfirm", completed.offerExport)
            val expectedMessage = when (operation) {
                "cardLayout" -> "Card layout updated."
                "searchIncludes" -> "Search fields updated."
                "prefsConfirm" -> "7 settings imported."
                else -> ""
            }
            assertEquals(expectedMessage, completed.message)
            assertEquals("offlineotp-preferences.json", request.exportFilename)
            assertTrue(controller.draftSnapshot().isEmpty())
            assertEquals("", controller.navigation.key)
            assertFalse(controller.completePreferences(request, "saved", 7, 12, true).accepted)
        }
    }

    @Test fun staleAndForeignCompletionsCannotOfferFilesOrAlterNewForms() {
        for (operation in operations) for (transition in listOf("close", "open", "replace", "session", "locked")) {
            val controller = controller(operation)
            val request = checkNotNull(controller.beginPreferences(12, true, true))
            when (transition) {
                "close" -> controller.close()
                "open" -> controller.open("editor", 12, false)
                "replace" -> controller.replaceDraft(mapOf("label" to "new"))
            }
            val before = controller.draftSnapshot()
            val completed = controller.completePreferences(request, "saved", 3,
                if (transition == "session") 13 else 12, transition != "locked")
            assertFalse(completed.accepted)
            assertFalse(completed.offerExport)
            assertFalse(completed.clearImport)
            assertFalse(completed.refreshDisplay)
            assertEquals(before, controller.draftSnapshot())
            assertFalse(controller.submitting)
        }
        val first = controller("prefsExportConfirm")
        val second = controller("prefsExportConfirm")
        val request = checkNotNull(first.beginPreferences(12, true, true))
        checkNotNull(second.beginPreferences(12, true, true))
        assertFalse(second.completePreferences(request, "saved", 0, 12, true).accepted)
        assertTrue(second.submitting)
    }

    @Test fun invalidAndUnknownOutcomesNeverBecomeSuccessAndImportCountsMustBeValid() {
        for (operation in operations) {
            val controller = controller(operation)
            val request = checkNotNull(controller.beginPreferences(12, true, true))
            assertFalse(controller.completePreferences(request, "unexpected", 1, 12, true).closeSurface)
        }
        for (operation in listOf("cardLayout", "prefsConfirm")) {
            val controller = controller(operation)
            val request = checkNotNull(controller.beginPreferences(12, true, true))
            val completed = controller.completePreferences(request, "invalid", 0, 12, true)
            assertFalse(completed.closeSurface)
            assertTrue(completed.message.startsWith(if (operation == "cardLayout") "Choose valid" else "That file is not"))
        }
        val controller = controller("prefsConfirm")
        val request = checkNotNull(controller.beginPreferences(12, true, true))
        assertFalse(controller.completePreferences(request, "saved", -1, 12, true).clearImport)
    }
}
