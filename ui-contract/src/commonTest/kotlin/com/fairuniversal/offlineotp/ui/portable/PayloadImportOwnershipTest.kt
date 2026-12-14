package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class PayloadImportOwnershipTest {
    private class Port : PortablePayloadImportPort {
        var generation = 1L
        var permitted = true
        var execute: (PortablePayloadImportRequest) -> PortablePayloadImportReply = {
            assertNotNull(it.takePayload()); PortablePayloadImportReply("added", null)
        }
        var confirm: () -> PortablePayloadImportReply = { PortablePayloadImportReply("migration-imported", null) }
        var canceled = 0
        override fun payloadContext() = PortablePayloadImportContext(generation, permitted)
        override fun executePayload(request: PortablePayloadImportRequest) = execute(request)
        override fun confirmPayloadMigration(generation: Long) = confirm()
        override fun cancelPayloadMigration() { canceled++ }
    }
    @Test fun batchPolicyStaysFrozenAcrossProgressAndDuplicateParts() {
        val flow = PortablePayloadImportController(); val port = Port(); val policies = mutableListOf<Boolean>()
        port.execute = { request ->
            policies += request.allowAdditional; assertNotNull(request.takePayload()); assertNull(request.takePayload())
            PortablePayloadImportReply(if (policies.size == 1) "migration-progress" else "duplicate-part", null)
        }
        flow.submit(port, "part-1", true)
        assertTrue(flow.collecting)
        flow.submit(port, "part-1", false)
        assertEquals(listOf(true, true), policies)
        val form = flow.surface(link = "", collecting = true, cameraSupported = false,
            migrationNotice = null, allowAdditional = false)
        assertEquals("true", form.sections.flatMap { it.rows }.single { it.key == "allowAdditional" }.value)
        flow.cancel(); assertFalse(flow.collecting)
    }
    @Test fun deferredConfirmationClosesTheFormButDoesNotPublishImportedFeedback() {
        val flow = PortablePayloadImportController(); val port = Port()
        port.execute = { assertNotNull(it.takePayload()); PortablePayloadImportReply("migration-ready", null) }
        port.confirm = { PortablePayloadImportReply("migration-confirmation", null) }
        val result = flow.submit(port, "last-part", false)
        assertTrue(result.accepted); assertTrue(result.closeSurface); assertEquals("", result.message)
        assertFalse(flow.collecting)
    }
    @Test fun staleCompletionCancelsOnlyItsOwnBatchAndNeverPublishesSuccess() {
        val flow = PortablePayloadImportController(); val port = Port()
        port.execute = { it.takePayload(); port.generation++; PortablePayloadImportReply("added", null) }
        val result = flow.submit(port, "uri", false)
        assertFalse(result.accepted); assertFalse(result.closeSurface); assertEquals("", result.message)
        assertEquals(1, port.canceled)
    }
    @Test fun reentryAndUnconsumedRequestsCannotCauseEffectsOrSuccess() {
        val flow = PortablePayloadImportController(); val port = Port()
        port.execute = {
            assertFalse(flow.submit(port, "nested", false).accepted)
            // Claiming success without consuming the admitted request must fail closed.
            PortablePayloadImportReply("added", null)
        }
        assertFalse(flow.submit(port, "uri", false).accepted)
        assertEquals(1, port.canceled)
        port.execute = { error("oversized input must not execute") }
        assertFalse(flow.submit(port, "x".repeat(PortableInputBounds.MAX_URI_CHARS + 1), false).accepted)
    }
    @Test fun commonFeedbackDistinguishesDuplicatesStorageFailureAndProgress() {
        val words = VaultControllerStrings()
        assertEquals(words.payloadDuplicateEntry, PayloadImportPresentation.message(PortablePayloadImportReply("duplicate-entry", null), words))
        assertEquals(words.payloadSaveFailed, PayloadImportPresentation.message(PortablePayloadImportReply("save-failed", null), words))
        val progress = PortablePayloadImportReply("migration-progress", null).also { it.received = 1; it.expected = 3 }
        assertTrue(PayloadImportPresentation.message(progress, words).contains("1 of 3"))
    }
}
