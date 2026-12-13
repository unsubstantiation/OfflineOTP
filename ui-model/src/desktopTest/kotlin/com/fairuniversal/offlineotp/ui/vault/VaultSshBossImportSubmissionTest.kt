package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultSshBossImportSubmissionTest {
    private val candidates = listOf(PortableInterchangeCandidate(0, "SSH_KEY", "key"),
        PortableInterchangeCandidate(1, "PASSWORD", "session"))
    private fun controller() = PortableVaultController().also { it.openSshBossImport(8) }
    private fun ready() = controller().also {
        val r = checkNotNull(it.beginSshBossRead(true, 0, 8, true))
        assertEquals("", r.takePassword())
        assertTrue(it.completeSshBossRead(r, candidates, true, 8, true).accepted)
        it.change("sshBossImportSelected", "0,1", true, false)
    }
    @Test fun readCredentialIsOneUseRedactedAndBusyBlocksEditsAndDuplicateWork() {
        val c = controller()
        c.change("sshBossPassword", "secret", true, false)
        val r = checkNotNull(c.beginSshBossRead(true, 4096, 8, true))
        assertFalse(c.draftSnapshot().containsKey("sshBossPassword"))
        assertFalse(r.toString().contains("secret"))
        assertTrue(c.sshBossImportSurface(false).busy)
        assertFalse(c.change("sshBossPassword", "other", true, false).accepted)
        assertFalse(c.invalidateSshBossRead())
        assertFalse(c.acceptsSshBossSource(8, true))
        assertEquals(null, c.beginSshBossRead(true, 0, 8, true))
        assertEquals(null, c.beginSshBossImport(2, 8, true))
        assertEquals("secret", r.takePassword())
        assertEquals(null, r.takePassword())
        assertTrue(c.completeSshBossRead(r, candidates, true, 8, true).accepted)
        assertFalse(c.sshBossImportSurface(false).busy)
        assertFalse(c.completeSshBossRead(r, candidates, true, 8, true).accepted)
    }
    @Test fun readAdmissionRejectsMissingSourceOversizeAndWrongSessionAndReleasesPassword() {
        for ((hasFile, keySize, generation, authorized) in listOf(
            ReadContext(false, 0, 8, true), ReadContext(true, -1, 8, true), ReadContext(true, 4097, 8, true),
            ReadContext(true, 0, 9, true), ReadContext(true, 0, 8, false))) {
            val c = controller()
            c.change("sshBossPassword", "secret", true, false)
            assertEquals(null, c.beginSshBossRead(hasFile, keySize, generation, authorized))
            assertFalse(c.draftSnapshot().containsKey("sshBossPassword"))
            assertTrue(c.submitError.isNotEmpty())
        }
        val c = controller()
        c.change("sshBossPassword", "x".repeat(1025), true, false)
        assertEquals(null, c.beginSshBossRead(true, 0, 8, true))
    }
    @Test fun failedEmptyAndInvalidDecodeCannotPublishImportableCandidates() {
        for ((records, decoded) in listOf(candidates to false, emptyList<PortableInterchangeCandidate>() to true,
            listOf(PortableInterchangeCandidate(1, "SSH_KEY", "bad")) to true,
            listOf(PortableInterchangeCandidate(0, "EMAIL", "bad")) to true)) {
            val c = controller()
            val r = checkNotNull(c.beginSshBossRead(true, 0, 8, true))
            val result = c.completeSshBossRead(r, records, decoded, 8, true)
            assertTrue(result.accepted)
            assertTrue(result.message.isNotEmpty())
            c.change("sshBossImportSelected", "0", true, false)
            assertEquals(null, c.beginSshBossImport(1, 8, true))
        }
    }
    @Test fun rawSelectionValidationRejectsMalformedDuplicateAndMismatchedCandidates() {
        for (selection in listOf("", "0,0", "0,bad", "2", "-1", "2147483648")) {
            val c = ready()
            val change = c.change("sshBossImportSelected", selection, true, false)
            assertTrue(change.accepted)
            assertEquals(null, c.beginSshBossImport(2, 8, true))
        }
        assertEquals(null, ready().beginSshBossImport(1, 8, true))
        assertEquals(null, ready().beginSshBossImport(2, 9, true))
        assertEquals(null, ready().beginSshBossImport(2, 8, false))
    }
    @Test fun changedPasswordKeyAndRereadInvalidateOldSelection() {
        val c = ready()
        c.change("sshBossPassword", "new", true, false)
        assertEquals(null, c.beginSshBossImport(2, 8, true))
        val key = ready()
        assertTrue(key.invalidateSshBossRead())
        assertEquals(null, key.beginSshBossImport(2, 8, true))
        val reread = ready()
        val r = checkNotNull(reread.beginSshBossRead(true, 0, 8, true))
        reread.completeSshBossRead(r, candidates, true, 8, true)
        assertEquals(null, reread.beginSshBossImport(2, 8, true))
    }
    @Test fun importFailureRetryAndSuccessAreOwnedByCommon() {
        val c = ready()
        val r = checkNotNull(c.beginSshBossImport(2, 8, true))
        assertEquals(listOf("0", "1"), r.indices)
        assertFalse(c.completeSshBossImport(r, false, -1, "", 8, true).closeSurface)
        assertTrue(c.submitError.isNotEmpty())
        val retry = checkNotNull(c.beginSshBossImport(2, 8, true))
        val result = c.completeSshBossImport(retry, true, 1, null, 8, true)
        assertTrue(result.closeSurface)
        assertEquals("Merged 1 new entry into the vault", result.message)
        assertTrue(c.draftSnapshot().isEmpty())
        assertFalse(c.completeSshBossImport(retry, true, 1, null, 8, true).accepted)
    }
    @Test fun cancellationReopeningAndAuthorityChangesRejectOldResults() {
        val c = controller()
        c.change("sshBossPassword", "secret", true, false)
        val read = checkNotNull(c.beginSshBossRead(true, 0, 8, true))
        c.close()
        assertEquals(null, read.takePassword())
        c.openSshBossImport(8)
        assertFalse(c.completeSshBossRead(read, candidates, true, 8, true).accepted)
        for (mode in 0..2) {
            val other = ready()
            val request = checkNotNull(other.beginSshBossImport(2, 8, true))
            if (mode == 0) other.openSshBossImport(8)
            assertFalse(other.completeSshBossImport(request, true, 2, null, if (mode == 1) 9 else 8, mode != 2).accepted)
        }
    }
    private data class ReadContext(val hasFile: Boolean, val keySize: Long, val generation: Long, val authorized: Boolean)
}
