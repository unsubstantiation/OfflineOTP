package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultRestoreSubmissionTest {
    private fun controller() = PortableVaultController().also {
        it.open("restore", 71, false)
        it.replaceDraft(mapOf("password" to "backup-secret", "restoreFormat" to "vault-copy", "andOtpVariant" to "encrypted"))
    }
    private fun preview(controller: PortableVaultController) {
        val request = checkNotNull(controller.beginRestorePreview(true, 71, true))
        assertEquals("backup-secret", request.takePassword())
        assertEquals(null, request.takePassword())
        assertTrue(controller.completeRestorePreview(request, 2, null, 71, true).accepted)
    }

    @Test fun previewHandsOffPasswordOnceAndPublishesOnlyTheCount() {
        val controller = controller()
        val request = checkNotNull(controller.beginRestorePreview(true, 71, true))
        assertFalse(request.toString().contains("backup-secret"))
        assertFalse(controller.draftSnapshot().containsKey("password"))
        assertTrue(controller.restoreSurface().busy)
        assertFalse(controller.change("password", "duplicate", true, false).accepted)
        assertEquals(null, controller.beginRestorePreview(true, 71, true))
        assertEquals(null, controller.beginRestore(true, true, 71, true))
        assertEquals("backup-secret", request.takePassword())
        assertEquals(null, request.takePassword())
        val completion = controller.completeRestorePreview(request, 2, null, 71, true)
        assertFalse(completion.closeSurface)
        assertEquals("2", controller.draftSnapshot()["previewCount"])
    }

    @Test fun formatAndPasswordAdmissionNeverRetainsRejectedCredentials() {
        for (values in listOf(mapOf("restoreFormat" to "guess"), mapOf("andOtpVariant" to "plain"),
            mapOf("restoreFormat" to "andotp", "andOtpVariant" to "guess"), mapOf("password" to ""),
            mapOf("password" to "x".repeat(1025)))) {
            val controller = controller()
            controller.replaceDraft(controller.draftSnapshot() + values)
            assertEquals(null, controller.beginRestorePreview(true, 71, true))
            assertFalse(controller.draftSnapshot().containsKey("password"))
        }
        for (variant in listOf("plain", "pre063", "encrypted")) {
            val controller = controller()
            controller.replaceDraft(mapOf("restoreFormat" to "andotp", "andOtpVariant" to variant,
                "password" to if (variant == "plain") "" else "backup-secret"))
            assertTrue(controller.beginRestorePreview(true, 71, true) != null)
        }
        assertEquals(null, controller().beginRestorePreview(false, 71, true))
        assertEquals(null, controller().beginRestorePreview(true, 72, true))
        assertEquals(null, controller().beginRestorePreview(true, 71, false))
    }

    @Test fun confirmationRequiresNativePreviewAndChangingDecodeInputsInvalidatesIt() {
        for (field in listOf("password", "restoreFormat", "andOtpVariant")) {
            val controller = controller()
            preview(controller)
            val change = controller.change(field, if (field == "password") "retry-secret" else "andotp", true, false)
            assertTrue(change.invalidatesRestorePreview)
            assertFalse(controller.draftSnapshot().containsKey("previewCount"))
            assertEquals(null, controller.beginRestore(true, true, 71, true))
        }
        val controller = controller()
        preview(controller)
        assertEquals(null, controller.beginRestore(true, false, 71, true))
        assertFalse(controller.draftSnapshot().containsKey("previewCount"))
        val invalidMode = controller()
        preview(invalidMode)
        invalidMode.change("replace", "not-a-boolean", true, false)
        assertEquals(null, invalidMode.beginRestore(true, true, 71, true))
    }

    @Test fun mergeAndReplaceResultsAreCommonAndClearTheFileOnlyOnSuccess() {
        for ((replace, added, total, expected) in listOf(
            listOf("false", "0", "3", "The backup had no entries the vault does not already hold."),
            listOf("false", "1", "3", "Merged 1 new entry into the vault"),
            listOf("true", "2", "2", "Restored 2 entries"))) {
            val controller = controller()
            preview(controller)
            controller.change("replace", replace, true, false)
            val request = checkNotNull(controller.beginRestore(true, true, 71, true))
            assertEquals(replace == "true", request.replace)
            val completion = controller.completeRestore(request, true, added.toLong(), total.toLong(), null, 71, true)
            assertTrue(completion.accepted)
            assertTrue(completion.closeSurface)
            assertTrue(completion.clearFile)
            assertTrue(completion.discardPreview)
            assertEquals(expected, completion.message)
            assertTrue(controller.draftSnapshot().isEmpty())
        }
    }

    @Test fun failedInstallCannotReuseConsumedPreviewButCanDecodeAgain() {
        val controller = controller()
        preview(controller)
        val request = checkNotNull(controller.beginRestore(true, true, 71, true))
        val completion = controller.completeRestore(request, false, -1, -1, "Disk refused write.", 71, true)
        assertTrue(completion.accepted)
        assertFalse(completion.closeSurface)
        assertFalse(completion.clearFile)
        assertTrue(completion.discardPreview)
        assertEquals("Disk refused write.", controller.restoreSurface().message)
        assertEquals(null, controller.beginRestore(true, true, 71, true))
        controller.change("password", "backup-secret", true, false)
        preview(controller)
        assertTrue(controller.beginRestore(true, true, 71, true) != null)
    }

    @Test fun cancelledAndStalePreviewAndInstallResultsCannotMutateANewerForm() {
        for (install in listOf(false, true)) for (transition in listOf("close", "open", "replace", "session", "locked")) {
            val controller = controller()
            if (install) preview(controller)
            val decode = if (!install) checkNotNull(controller.beginRestorePreview(true, 71, true)) else null
            val restore = if (install) checkNotNull(controller.beginRestore(true, true, 71, true)) else null
            when (transition) {
                "close" -> controller.close()
                "open" -> controller.open("editor", 71, false)
                "replace" -> controller.replaceDraft(mapOf("label" to "new"))
            }
            val before = controller.draftSnapshot()
            val generation = if (transition == "session") 72L else 71L
            if (decode != null) {
                assertFalse(controller.completeRestorePreview(decode, 2, null, generation, transition != "locked").accepted)
                assertEquals(null, decode.takePassword())
            } else {
                assertFalse(controller.completeRestore(checkNotNull(restore), true, 2, 2, null, generation, transition != "locked").accepted)
            }
            assertEquals(before, controller.draftSnapshot())
            assertFalse(controller.submitting)
        }
    }
}
