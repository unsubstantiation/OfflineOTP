package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class MigrationImportWorkflowTest {
    private fun code(index: Int = 0, size: Int = 1, id: Int = 42, label: String = "x"): String {
        val name = label.encodeToByteArray()
        val account = byteArrayOf(10, 3, 1, 2, 3, 18, name.size.toByte()) + name + byteArrayOf(32, 1, 40, 1, 48, 2)
        val bytes = byteArrayOf(10, account.size.toByte()) + account + byteArrayOf(16, 1, 24, size.toByte(), 32, index.toByte(), 40, id.toByte())
        return "otpauth-migration://offline?data=" + kotlin.io.encoding.Base64.Default.encode(bytes)
    }
    private fun ready() = MigrationImportWorkflow(7).also { assertTrue(it.add(code(), 7, true, 42).ready) }

    @Test fun ordersPartsPreparesPreviewAndTransfersDocumentOnlyOnce() {
        val workflow = MigrationImportWorkflow(7)
        val first = workflow.add(code(1, 2, label = "second"), 7, true, 42)
        assertFalse(first.ready)
        assertTrue(workflow.collecting)
        assertEquals(1, first.received)
        assertEquals(2, first.expected)
        assertNull(workflow.previewDocument())
        val final = workflow.add(code(0, 2, label = "first"), 7, true, 43)
        assertTrue(final.ready)
        assertEquals(2, final.received)
        assertEquals(2, final.expected)
        assertFalse(workflow.collecting)
        val preview = assertNotNull(workflow.previewDocument())
        val models = assertNotNull(EntryModelCodec().decode(preview).models)
        assertEquals(listOf("first", "second"), models.map { it.label })
        assertTrue(models.all { it.thumbnail == "" && it.lastUsed == 43L })
        assertEquals(preview, workflow.consume(preview, 7, true).json)
        assertNull(workflow.previewDocument())
        assertNull(workflow.consume(null, 7, true).json)
        assertEquals("MigrationImportWorkflow(redacted)", workflow.toString())
    }
    @Test fun malformedDuplicateAndForeignCodesPreserveOriginalBatch() {
        val workflow = MigrationImportWorkflow(7)
        workflow.add(code(0, 2), 7, true, 42)
        assertEquals(MigrationPresentation.invalid, workflow.add("invalid", 7, true, 42).message)
        assertEquals(MigrationPresentation.alreadyScanned, workflow.add(code(0, 2), 7, true, 42).message)
        assertEquals(MigrationPresentation.wrongBatch, workflow.add(code(1, 2, id = 99), 7, true, 42).message)
        assertEquals(1, workflow.received)
        assertTrue(workflow.collecting)
        assertTrue(workflow.add(code(1, 2, label = "other"), 7, true, 42).ready)
    }
    @Test fun staleLockedOrCancelledCollectionCannotCompleteOrTransfer() {
        for (mode in 0..2) {
            val workflow = MigrationImportWorkflow(7)
            workflow.add(code(0, 2), 7, true, 42)
            if (mode == 2) workflow.cancel()
            assertFalse(workflow.add(code(1, 2), if (mode == 0) 8 else 7, mode != 1, 42).ready)
            assertFalse(workflow.collecting)
            assertNull(workflow.previewDocument())
            assertNull(workflow.consume(null, 7, true).json)
        }
    }
    @Test fun staleLockedOrCancelledConfirmationDestroysPendingDocument() {
        for (mode in 0..2) {
            val workflow = ready()
            if (mode == 2) workflow.cancel()
            assertNull(workflow.consume(null, if (mode == 0) 8 else 7, mode != 1).json)
            assertNull(workflow.previewDocument())
            assertNull(workflow.consume(null, 7, true).json)
        }
    }
    @Test fun mismatchedInvalidOrReorderedPreviewConsumesTicket() {
        for (expected in listOf("invalid", "[]", assertNotNull(ready().previewDocument()).replace("\"x\"", "\"different\""))) {
            val workflow = ready()
            assertNull(workflow.consume(expected, 7, true).json)
            assertNull(workflow.previewDocument())
            assertNull(workflow.consume(null, 7, true).json)
        }
        val workflow = MigrationImportWorkflow(7)
        workflow.add(code(0, 2, label = "first"), 7, true, 42)
        workflow.add(code(1, 2, label = "second"), 7, true, 42)
        val models = assertNotNull(EntryModelCodec().decode(assertNotNull(workflow.previewDocument())).models)
        val reversed = assertNotNull(EntryModelCodec().encodeRecords(models.reversed().map { it.recordJson }))
        assertNull(workflow.consume(reversed, 7, true).json)
    }
    @Test fun identityAdmissionPreservesStoredMetadataRatherThanApplyingCallerChanges() {
        val workflow = ready()
        val original = assertNotNull(workflow.previewDocument())
        val changed = assertNotNull(EntryMutationCodec().setThumbnail(original, "changed").json)
        val accepted = assertNotNull(workflow.consume(changed, 7, true).json)
        assertEquals(original, accepted)
        assertFalse(accepted.contains("changed"))
    }
    @Test fun newCodeRevokesCompletedPreviewAndCancelIsIdempotent() {
        val workflow = ready()
        val original = assertNotNull(workflow.previewDocument())
        val status = workflow.add(code(0, 2, label = "fresh"), 7, true, 99)
        assertFalse(status.ready)
        assertTrue(workflow.collecting)
        assertNull(workflow.previewDocument())
        assertNull(workflow.consume(original, 7, true).json)
        assertFalse(workflow.collecting)
        assertFalse(workflow.add(code(1, 2), 7, true, 99).ready)
        workflow.cancel(); workflow.cancel()
        assertFalse(workflow.collecting)
        assertNull(workflow.previewDocument())
    }
}
