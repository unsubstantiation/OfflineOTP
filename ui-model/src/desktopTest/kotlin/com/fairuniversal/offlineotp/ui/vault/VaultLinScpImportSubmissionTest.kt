package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultLinScpImportSubmissionTest {
    private val candidates = listOf(PortableInterchangeCandidate(0, "SSH_KEY", "key"),
        PortableInterchangeCandidate(1, "PASSWORD", "session"))
    private fun controller() = PortableVaultController().also { it.openLinScpImport(8) }
    private fun ready() = controller().also {
        val r = checkNotNull(it.beginLinScpRead(true, 0, 8, true))
        assertEquals("", r.takePassword())
        assertTrue(it.completeLinScpRead(r, candidates, true, 8, true).accepted)
        it.change("linScpImportSelected", "0,1", true, false)
    }
    @Test fun readCredentialIsOneUseRedactedAndBusyBlocksEditsAndDuplicateWork() {
        val c = controller()
        c.change("linScpPassword", "secret", true, false)
        val r = checkNotNull(c.beginLinScpRead(true, 4096, 8, true))
        assertFalse(c.draftSnapshot().containsKey("linScpPassword"))
        assertFalse(r.toString().contains("secret"))
        assertTrue(c.linScpImportSurface(false).busy)
        assertFalse(c.change("linScpPassword", "other", true, false).accepted)
        assertFalse(c.invalidateLinScpRead())
        assertFalse(c.acceptsLinScpSource(8, true))
        assertEquals(null, c.beginLinScpRead(true, 0, 8, true))
        assertEquals(null, c.beginLinScpImport(2, 8, true))
        assertEquals("secret", r.takePassword())
        assertEquals(null, r.takePassword())
        assertTrue(c.completeLinScpRead(r, candidates, true, 8, true).accepted)
        assertFalse(c.linScpImportSurface(false).busy)
        assertFalse(c.completeLinScpRead(r, candidates, true, 8, true).accepted)
    }
    @Test fun readAdmissionRejectsMissingSourceOversizeAndWrongSessionAndReleasesPassword() {
        for ((hasFile, keySize, generation, authorized) in listOf(
            ReadContext(false, 0, 8, true), ReadContext(true, -1, 8, true), ReadContext(true, 4097, 8, true),
            ReadContext(true, 0, 9, true), ReadContext(true, 0, 8, false))) {
            val c = controller()
            c.change("linScpPassword", "secret", true, false)
            assertEquals(null, c.beginLinScpRead(hasFile, keySize, generation, authorized))
            assertFalse(c.draftSnapshot().containsKey("linScpPassword"))
            assertTrue(c.submitError.isNotEmpty())
        }
        val c = controller()
        c.change("linScpPassword", "x".repeat(1025), true, false)
        assertEquals(null, c.beginLinScpRead(true, 0, 8, true))
    }
    @Test fun failedEmptyAndInvalidDecodeCannotPublishImportableCandidates() {
        for ((records, decoded) in listOf(candidates to false, emptyList<PortableInterchangeCandidate>() to true,
            listOf(PortableInterchangeCandidate(1, "SSH_KEY", "bad")) to true,
            listOf(PortableInterchangeCandidate(0, "EMAIL", "bad")) to true)) {
            val c = controller()
            val r = checkNotNull(c.beginLinScpRead(true, 0, 8, true))
            val result = c.completeLinScpRead(r, records, decoded, 8, true)
            assertTrue(result.accepted)
            assertTrue(result.message.isNotEmpty())
            c.change("linScpImportSelected", "0", true, false)
            assertEquals(null, c.beginLinScpImport(1, 8, true))
        }
    }
    @Test fun rawSelectionValidationRejectsMalformedDuplicateAndMismatchedCandidates() {
        for (selection in listOf("", "0,0", "0,bad", "2", "-1", "2147483648")) {
            val c = ready()
            val change = c.change("linScpImportSelected", selection, true, false)
            assertTrue(change.accepted)
            assertEquals(null, c.beginLinScpImport(2, 8, true))
        }
        assertEquals(null, ready().beginLinScpImport(1, 8, true))
        assertEquals(null, ready().beginLinScpImport(2, 9, true))
        assertEquals(null, ready().beginLinScpImport(2, 8, false))
    }
    @Test fun changedPasswordKeyAndRereadInvalidateOldSelection() {
        val c = ready()
        c.change("linScpPassword", "new", true, false)
        assertEquals(null, c.beginLinScpImport(2, 8, true))
        val key = ready()
        assertTrue(key.invalidateLinScpRead())
        assertEquals(null, key.beginLinScpImport(2, 8, true))
        val reread = ready()
        val r = checkNotNull(reread.beginLinScpRead(true, 0, 8, true))
        reread.completeLinScpRead(r, candidates, true, 8, true)
        assertEquals(null, reread.beginLinScpImport(2, 8, true))
    }
    @Test fun importFailureRetryAndSuccessAreOwnedByCommon() {
        val c = ready()
        val r = checkNotNull(c.beginLinScpImport(2, 8, true))
        assertEquals(listOf("0", "1"), r.indices)
        assertFalse(c.completeLinScpImport(r, false, -1, "", 8, true).closeSurface)
        assertTrue(c.submitError.isNotEmpty())
        val retry = checkNotNull(c.beginLinScpImport(2, 8, true))
        val result = c.completeLinScpImport(retry, true, 1, null, 8, true)
        assertTrue(result.closeSurface)
        assertEquals("Merged 1 new entry into the vault", result.message)
        assertTrue(c.draftSnapshot().isEmpty())
        assertFalse(c.completeLinScpImport(retry, true, 1, null, 8, true).accepted)
    }
    @Test fun cancellationReopeningAndAuthorityChangesRejectOldResults() {
        val c = controller()
        c.change("linScpPassword", "secret", true, false)
        val read = checkNotNull(c.beginLinScpRead(true, 0, 8, true))
        c.close()
        assertEquals(null, read.takePassword())
        c.openLinScpImport(8)
        assertFalse(c.completeLinScpRead(read, candidates, true, 8, true).accepted)
        for (mode in 0..2) {
            val other = ready()
            val request = checkNotNull(other.beginLinScpImport(2, 8, true))
            if (mode == 0) other.openLinScpImport(8)
            assertFalse(other.completeLinScpImport(request, true, 2, null, if (mode == 1) 9 else 8, mode != 2).accepted)
        }
    }
    private data class ReadContext(val hasFile: Boolean, val keySize: Long, val generation: Long, val authorized: Boolean)
}
