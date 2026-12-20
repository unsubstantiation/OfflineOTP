package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultFileArrivalSubmissionTest {
    private class Port : PortableFileArrivalPort {
        var generation = 8L
        var source = "file-A"
        var permitted = true
        var hasFile = true
        var inspections = 0
        var imports = 0
        var inspection = PortableFileInspection(true, 2, null)
        var imported = PortableFileAutoImport(true, 2)
        var inspectAction: (() -> Unit)? = null
        var importAction: (() -> Unit)? = null
        override fun fileArrivalContext() = PortableFileArrivalContext(generation, source, permitted, hasFile)
        override fun inspectArrivingFile(request: PortableFileArrivalRequest): PortableFileInspection {
            assertEquals(source, request.source)
            inspections++; inspectAction?.invoke(); return inspection
        }
        override fun importArrivingPlainEmail(request: PortableFileArrivalRequest): PortableFileAutoImport {
            imports++; importAction?.invoke(); return imported
        }
    }
    @Test fun routesEverySupportedFileToItsSharedFormWithOnlyRequiredDraft() {
        for ((kind, target) in mapOf("backup" to "restore", "preferences" to "prefsConfirm", "fairEmail" to "fairEmailImport",
            "passwordsCsv" to "passwordImportChoice", "thunderbird" to "thunderbirdConfirm", "sshBoss" to "sshBossImport")) {
            val p = Port()
            val result = PortableFileArrivalController().submit(p, kind)
            assertTrue(result.accepted)
            assertFalse(result.clearSource)
            assertEquals(target, result.destination)
            assertEquals(0, p.imports)
            assertEquals(if (kind == "thunderbird") mapOf("previewCount" to "2") else if (kind in listOf("backup", "preferences"))
                mapOf("password" to "") else emptyMap<String, String>(), result.draft)
        }
    }
    @Test fun admissionAndUnknownKindsNeverExecuteCapabilities() {
        for (mode in 0..3) {
            val p = Port()
            when (mode) { 0 -> p.permitted = false; 1 -> p.hasFile = false; 2 -> p.source = "" }
            val result = PortableFileArrivalController().submit(p, if (mode == 3) "guess" else "backup")
            assertEquals(0, p.inspections)
            assertEquals(0, p.imports)
            assertEquals("", result.destination)
        }
    }
    @Test fun plaintextEmailImportsImmediatelyButFailureReturnsToCredentialForm() {
        for (saved in listOf(true, false)) {
            val p = Port()
            p.inspection = PortableFileInspection(false, -1, null)
            p.imported = PortableFileAutoImport(saved, if (saved) 1 else -1)
            val result = PortableFileArrivalController().submit(p, "fairEmail")
            assertEquals(1, p.imports)
            assertEquals(saved, result.clearSource)
            assertEquals(if (saved) "" else "fairEmailImport", result.destination)
            if (saved) assertEquals("Merged 1 new entry into the vault", result.message)
        }
    }
    @Test fun invalidThunderbirdPreviewClearsSourceWithoutOfferingImport() {
        for (count in listOf(-1L, 0L, Int.MAX_VALUE.toLong() + 1)) {
            val p = Port()
            p.inspection = PortableFileInspection(false, count, "")
            val result = PortableFileArrivalController().submit(p, "thunderbird")
            assertEquals("", result.destination)
            assertTrue(result.clearSource)
            assertTrue(result.message.isNotEmpty())
        }
    }
    @Test fun changedSourceAuthorityCancellationAndMissingFilePreventLateRoutingOrImport() {
        for (mode in 0..4) {
            val c = PortableFileArrivalController()
            val p = Port()
            p.inspection = PortableFileInspection(false, 2, null)
            p.inspectAction = { when (mode) { 0 -> p.source = "file-B"; 1 -> p.generation++; 2 -> p.permitted = false; 3 -> c.cancel(); else -> p.hasFile = false } }
            assertFalse(c.submit(p, "fairEmail").accepted)
            assertEquals(0, p.imports)
            assertFalse(c.busy)
        }
    }
    @Test fun reentrantSubmissionBlockedAndRevokedPersistenceResultCannotPublishSuccess() {
        val c = PortableFileArrivalController()
        val p = Port()
        p.inspection = PortableFileInspection(false, -1, null)
        p.inspectAction = { assertTrue(c.busy); assertFalse(c.submit(p, "backup").accepted) }
        p.importAction = { p.source = "file-B" }
        assertFalse(c.submit(p, "fairEmail").accepted)
        assertFalse(c.busy)
        assertEquals(1, p.inspections)
        assertEquals(1, p.imports)
    }
    @Test fun capabilityExceptionsAreSanitizedAndCannotPublishImportSuccess() {
        val c = PortableFileArrivalController()
        val p = Port()
        p.inspectAction = { error("secret source path") }
        val failedRead = c.submit(p, "thunderbird")
        assertTrue(failedRead.clearSource)
        assertFalse(failedRead.message.contains("secret"))
        p.inspectAction = null
        p.inspection = PortableFileInspection(false, -1, null)
        p.importAction = { error("secret password") }
        val failedImport = c.submit(p, "fairEmail")
        assertFalse(failedImport.clearSource)
        assertEquals("fairEmailImport", failedImport.destination)
        assertFalse(failedImport.message.contains("secret"))
        assertFalse(c.busy)
    }

}
