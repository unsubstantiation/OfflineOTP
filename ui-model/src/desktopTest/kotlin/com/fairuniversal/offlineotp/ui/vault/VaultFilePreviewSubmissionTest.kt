package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultFilePreviewSubmissionTest {
    private fun controller(operation: String = "fairEmailImport") = PortableVaultController().also {
        it.open(operation, 8, false)
        it.bindFileImportSource("file-A")
        it.change("password", "secret", true, false)
    }
    @Test fun readConsumesOneUseCredentialAndKeepsItPrivatelyForOneConfirmation() {
        val c = controller()
        assertEquals(null, c.beginFileImport(8, true, true, "file-A"))
        c.change("password", "secret", true, false)
        val r = checkNotNull(c.beginFilePreview("file-A", true, 8, true))
        assertTrue(c.submitting)
        assertFalse(c.draftSnapshot().containsKey("password"))
        assertFalse(r.toString().contains("secret"))
        assertFalse(c.change("password", "new", true, false).accepted)
        assertEquals("secret", r.takePassword())
        assertEquals(null, r.takePassword())
        assertTrue(c.completeFilePreview(r, 2, null, "file-A", 8, true).accepted)
        assertEquals("2", c.draftSnapshot()["previewCount"])
        val install = checkNotNull(c.beginFileImport(8, true, true, "file-A"))
        assertEquals("secret", install.takePassword())
        assertEquals(null, install.takePassword())
        assertFalse(c.completeFileImport(install, false, -1, null, 8, true).closeSurface)
        assertEquals(null, c.beginFileImport(8, true, true, "file-A"))
    }
    @Test fun previewFailsOnChangedSourceSessionAuthorizationOrMissingHandoff() {
        for (mode in 0..3) {
            val c = controller()
            val r = checkNotNull(c.beginFilePreview("file-A", true, 8, true))
            if (mode != 3) r.takePassword()
            val result = c.completeFilePreview(r, 2, null, if (mode == 0) "file-B" else "file-A", if (mode == 1) 9 else 8, mode != 2)
            assertFalse(result.closeSurface)
            assertEquals(null, c.beginFileImport(8, true, true, "file-A"))
            assertEquals(null, r.takePassword())
        }
    }
    @Test fun cancellationRebindingAndPasswordModeChangesInvalidatePreviews() {
        for (mode in 0..3) {
            val c = controller()
            val r = checkNotNull(c.beginFilePreview("file-A", true, 8, true))
            r.takePassword()
            c.completeFilePreview(r, 2, null, "file-A", 8, true)
            when (mode) {
                0 -> c.close()
                1 -> c.bindFileImportSource("file-B")
                2 -> c.change("password", "changed", true, false)
                else -> c.replaceDraft(mapOf("label" to "changed"))
            }
            assertEquals(null, c.beginFileImport(8, true, true, "file-A"))
        }
        val c = controller("passwordImportChoice")
        val r = checkNotNull(c.beginFilePreview("file-A", true, 8, true))
        c.completeFilePreview(r, 2, null, "file-A", 8, true)
        c.change("passwordImportMode", "archive", true, false)
        assertEquals(null, c.beginFileImport(8, true, true, "file-A"))
    }
    @Test fun readValidationRejectsInvalidCountOversizePasswordAndMissingSource() {
        for (count in listOf(-1L, 0L, Int.MAX_VALUE.toLong() + 1)) {
            val c = controller()
            val r = checkNotNull(c.beginFilePreview("file-A", true, 8, true))
            r.takePassword()
            assertTrue(c.completeFilePreview(r, count, "", "file-A", 8, true).message.isNotEmpty())
            assertEquals(null, c.beginFileImport(8, true, true, "file-A"))
        }
        val c = controller()
        c.change("password", "x".repeat(1025), true, false)
        assertEquals(null, c.beginFilePreview("file-A", true, 8, true))
        assertFalse(c.draftSnapshot().containsKey("password"))
        assertEquals(null, controller().beginFilePreview("file-B", true, 8, true))
        assertEquals(null, controller().beginFilePreview("file-A", false, 8, true))
    }
    @Test fun staleCompletionCannotReplaceNewPreviewAndBrowserArchiveIsExplicit() {
        val c = controller("passwordImportChoice")
        val old = checkNotNull(c.beginFilePreview("file-A", true, 8, true))
        c.bindFileImportSource("file-B")
        c.change("passwordImportMode", "archive", true, false)
        val fresh = checkNotNull(c.beginFilePreview("file-B", true, 8, true))
        assertTrue(fresh.archive)
        assertFalse(c.completeFilePreview(old, 9, null, "file-A", 8, true).accepted)
        assertTrue(c.submitting)
        c.completeFilePreview(fresh, 2, null, "file-B", 8, true)
        assertTrue(checkNotNull(c.beginFileImport(8, true, true, "file-B")).archive)
    }
}
