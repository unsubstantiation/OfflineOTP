package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultSshBossExportSubmissionTest {
    private fun controller() = PortableVaultController().also {
        it.openSshBossExport(listOf(PortableInterchangeCandidate(2, "SSH_KEY", "key"),
            PortableInterchangeCandidate(5, "PASSWORD", "session"), PortableInterchangeCandidate(6, "EMAIL", "mail")), 4, 8)
        it.toggleSshBossExport(2)
        it.change("sshBossExportPassword", "secret", true, false)
        it.change("sshBossExportConfirm", "secret", true, false)
    }
    @Test fun composeSelectionCallbackIsOwnedByCommonAndPreservesRawValidation() {
        val c = controller()
        val change = c.change("sshBossSelectedIndices", "5", true, false)
        assertTrue(change.accepted)
        assertTrue(change.accepted)
        assertEquals(listOf("5"), checkNotNull(c.beginSshBossExport(4, listOf("5"), 8, true)).indices)
        val bad = controller()
        bad.change("sshBossSelectedIndices", "2,bad", true, false)
        assertEquals(null, bad.beginSshBossExport(4, listOf("2"), 8, true))
    }
    @Test fun credentialsAreOneUseAndBusyPreventsEditsAndDuplicateSubmits() {
        val c = controller()
        val r = checkNotNull(c.beginSshBossExport(4, listOf("2", "5"), 8, true))
        assertEquals(listOf("2"), r.indices)
        assertFalse(c.draftSnapshot().containsKey("sshBossExportPassword"))
        assertFalse(r.toString().contains("secret"))
        assertEquals("secret", r.takePassword())
        assertEquals(null, r.takePassword())
        assertTrue(c.sshBossExportSurface().busy)
        assertFalse(c.toggleSshBossExport(5))
        assertFalse(c.change("sshBossPlain", "true", true, false).accepted)
        assertEquals(null, c.beginSshBossExport(4, listOf("2"), 8, true))
        assertTrue(c.completeSshBossExport(r, true, null, 4, 8, true).closeSurface)
        assertFalse(c.completeSshBossExport(r, true, null, 4, 8, true).accepted)
    }
    @Test fun invalidSelectionsAndStaleAdmissionFailClosed() {
        for (selection in listOf("", "2,2", "6", "2,bad", "-1", "2147483648")) {
            val c = controller()
            c.replaceDraft(mapOf("selectedIndices" to selection, "sshBossPlain" to "true"))
            assertEquals(null, c.beginSshBossExport(4, listOf("2", "5", "6"), 8, true))
        }
        assertEquals(null, controller().beginSshBossExport(5, listOf("2"), 8, true))
        assertEquals(null, controller().beginSshBossExport(4, listOf("2"), 9, true))
        assertEquals(null, controller().beginSshBossExport(4, listOf("2"), 8, false))
        assertEquals(null, controller().beginSshBossExport(4, listOf("5"), 8, true))
        assertFalse(controller().toggleSshBossExport(6))
    }
    @Test fun passwordValidationAndPlainModeReleaseHiddenCredentials() {
        for (password in listOf("", "x".repeat(1025))) {
            val c = controller()
            c.change("sshBossExportPassword", password, true, false)
            c.change("sshBossExportConfirm", password, true, false)
            assertEquals(null, c.beginSshBossExport(4, listOf("2"), 8, true))
            assertFalse(c.draftSnapshot().containsKey("sshBossExportPassword"))
        }
        val c = controller()
        c.change("sshBossExportConfirm", "different", true, false)
        assertEquals(null, c.beginSshBossExport(4, listOf("2"), 8, true))
        c.change("sshBossPlain", "true", true, false)
        assertFalse(c.draftSnapshot().containsKey("sshBossExportConfirm"))
        val r = checkNotNull(c.beginSshBossExport(4, listOf("2"), 8, true))
        assertTrue(r.plainText)
        assertEquals("", r.takePassword())
    }
    @Test fun cancellationAndStaleCompletionDiscardCredentialsAndPreventDelivery() {
        val c = controller()
        val r = checkNotNull(c.beginSshBossExport(4, listOf("2"), 8, true))
        c.close()
        assertEquals(null, r.takePassword())
        c.openSshBossExport(emptyList(), 4, 8)
        assertFalse(c.completeSshBossExport(r, true, null, 4, 8, true).accepted)
        val other = controller()
        val pending = checkNotNull(other.beginSshBossExport(4, listOf("2"), 8, true))
        assertFalse(other.completeSshBossExport(pending, true, null, 5, 8, true).closeSurface)
        assertEquals(null, pending.takePassword())
    }
    @Test fun generationAndAuthorizationChangesRejectCompletionAndFailureAllowsExplicitRetry() {
        for (authorized in listOf(true, false)) {
            val c = controller()
            val r = checkNotNull(c.beginSshBossExport(4, listOf("2"), 8, true))
            assertFalse(c.completeSshBossExport(r, true, null, 4, if (authorized) 9 else 8, authorized).accepted)
        }
        val c = controller()
        val r = checkNotNull(c.beginSshBossExport(4, listOf("2"), 8, true))
        assertFalse(c.completeSshBossExport(r, false, "", 4, 8, true).closeSurface)
        assertTrue(c.submitError.isNotEmpty())
        assertEquals(null, c.beginSshBossExport(4, listOf("2"), 8, true))
        c.change("sshBossPlain", "true", true, false)
        assertTrue(c.beginSshBossExport(4, listOf("2"), 8, true) != null)
    }
}
