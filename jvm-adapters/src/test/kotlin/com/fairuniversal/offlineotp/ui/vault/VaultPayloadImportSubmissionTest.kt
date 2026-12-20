package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultPayloadImportSubmissionTest {
    private class Port : PortablePayloadImportPort {
        var generation = 7L
        var permitted = true
        var executions = 0
        var confirmations = 0
        var cancellations = 0
        var consume = true
        var contextFailure = false
        var executeFailure = false
        var confirmFailure = false
        var result = PortablePayloadImportReply("added", null)
        var confirmResult = PortablePayloadImportReply("migration-imported", "Imported accounts.")
        var onExecute: (() -> Unit)? = null
        var onConfirm: (() -> Unit)? = null
        var payload: String? = null
        var additional = false
        var request: PortablePayloadImportRequest? = null
        override fun payloadContext(): PortablePayloadImportContext {
            if (contextFailure) error("secret context")
            return PortablePayloadImportContext(generation, permitted)
        }
        override fun executePayload(request: PortablePayloadImportRequest): PortablePayloadImportReply {
            executions++
            this.request = request
            additional = request.allowAdditional
            if (consume) payload = request.takePayload()
            onExecute?.invoke()
            if (executeFailure) error("secret decode")
            return result
        }
        override fun confirmPayloadMigration(generation: Long): PortablePayloadImportReply {
            confirmations++
            assertEquals(this.generation, generation)
            onConfirm?.invoke()
            if (confirmFailure) error("secret persistence")
            return confirmResult
        }
        override fun cancelPayloadMigration() { cancellations++ }
    }
    @Test fun pastedAndImageInputsShareOneUseRequestAndSuccessCleanup() {
        val c = PortablePayloadImportController()
        val p = Port()
        c.imageDecoded("old-image")
        p.onExecute = {
            assertTrue(c.busy)
            assertTrue(c.surface("", false, true, null).busy)
            assertFalse(c.submit(p, "duplicate", true).accepted)
            assertFalse(p.request.toString().contains("secret"))
            assertEquals(null, p.request?.takePayload())
        }
        val result = c.submit(p, " \nsecret-link\n ", true)
        assertTrue(result.accepted)
        assertTrue(result.closeSurface)
        assertEquals("secret-link", p.payload)
        assertTrue(p.additional)
        assertFalse(c.imageReady)
        assertFalse(c.busy)
        assertEquals(1, p.executions)
    }
    @Test fun duplicateIssuerRetainsPrivateRetryUntilExplicitAdditionalConsent() {
        val c = PortablePayloadImportController()
        val p = Port()
        c.imageDecoded("secret-image")
        p.result = PortablePayloadImportReply("duplicate-issuer", null)
        val first = c.submitImage(p, false)
        assertFalse(first.closeSurface)
        assertTrue(c.imageReady)
        assertFalse(p.additional)
        assertFalse(first.message.contains("secret-image"))
        p.result = PortablePayloadImportReply("added", null)
        assertTrue(c.submitImage(p, true).closeSurface)
        assertTrue(p.additional)
        assertFalse(c.imageReady)
        assertFalse(c.submitImage(p, true).accepted)
    }
    @Test fun migrationPartsNeverConfirmUntilReadyAndConfirmationRunsOnce() {
        val c = PortablePayloadImportController()
        val p = Port()
        p.result = PortablePayloadImportReply("migration-progress", "1 of 2 codes.")
        assertFalse(c.submit(p, "part-one", false).closeSurface)
        assertEquals(0, p.confirmations)
        assertEquals("1 of 2 codes.", c.message)
        p.result = PortablePayloadImportReply("migration-ready", null)
        val result = c.submit(p, "part-two", false)
        assertTrue(result.closeSurface)
        assertEquals("Imported accounts.", result.message)
        assertEquals(1, p.confirmations)
    }
    @Test fun admissionAndHandoffFailuresDoNotExecuteOrConfirmAndReleaseRequests() {
        val c = PortablePayloadImportController()
        val p = Port()
        p.permitted = false
        assertFalse(c.submit(p, "secret", false).accepted)
        p.permitted = true
        assertFalse(c.submit(p, " \n ", false).accepted)
        p.contextFailure = true
        assertFalse(c.submit(p, "secret", false).accepted)
        assertEquals(0, p.executions)
        p.contextFailure = false
        p.consume = false
        p.result = PortablePayloadImportReply("migration-ready", null)
        assertFalse(c.submit(p, "secret", false).accepted)
        assertEquals(null, p.request?.takePayload())
        assertEquals(0, p.confirmations)
    }
    @Test fun revokedOrCancelledExecutionCannotConfirmOrPublish() {
        for (mode in 0..3) {
            val c = PortablePayloadImportController()
            val p = Port()
            p.result = PortablePayloadImportReply("migration-ready", null)
            p.onExecute = { when (mode) {
                0 -> p.generation++
                1 -> p.permitted = false
                2 -> c.cancel()
                else -> p.contextFailure = true
            } }
            assertFalse(c.submit(p, "secret", false).accepted)
            assertEquals(0, p.confirmations)
            assertFalse(c.busy)
            assertEquals(null, p.request?.takePayload())
        }
    }
    @Test fun revokedConfirmationCannotPublishSuccessAndUnknownResultsFailClosed() {
        for (mode in 0..2) {
            val c = PortablePayloadImportController()
            val p = Port()
            p.result = PortablePayloadImportReply("migration-ready", null)
            p.onConfirm = { when (mode) { 0 -> p.generation++; 1 -> p.permitted = false; else -> c.cancel() } }
            assertFalse(c.submit(p, "secret", false).accepted)
        }
        for (status in listOf("unknown", "added", "migration-ready", "migration-progress")) {
            val c = PortablePayloadImportController()
            val p = Port()
            p.result = PortablePayloadImportReply("migration-ready", null)
            p.confirmResult = PortablePayloadImportReply(status, null)
            assertFalse(c.submit(p, "secret", false).closeSurface)
        }
    }
    @Test fun exceptionsAreSanitizedAndExplicitRetryRemainsAvailable() {
        val c = PortablePayloadImportController()
        val p = Port()
        p.executeFailure = true
        val failed = c.submit(p, "secret", false)
        assertFalse(failed.closeSurface)
        assertFalse(failed.message.contains("secret"))
        p.executeFailure = false
        p.result = PortablePayloadImportReply("migration-ready", null)
        p.confirmFailure = true
        val failure = c.submit(p, "secret", false)
        assertFalse(failure.closeSurface)
        assertFalse(failure.message.contains("secret"))
        p.confirmFailure = false
        assertTrue(c.submit(p, "secret", false).closeSurface)
    }
    @Test fun imageFailureDiscardAndCancelClearPrivateState() {
        val c = PortablePayloadImportController()
        c.imageDecoded(null)
        assertTrue(c.imageFailed)
        c.imageDecoded("secret")
        assertTrue(c.imageReady)
        assertFalse(c.imageFailed)
        assertFalse(c.surface("", false, true, null).toString().contains("secret"))
        c.discardImage()
        assertFalse(c.imageReady)
        c.imageDecoded("secret")
        c.cancel()
        assertFalse(c.imageReady)
        assertFalse(c.imageFailed)
        assertEquals("", c.message)
    }
}
