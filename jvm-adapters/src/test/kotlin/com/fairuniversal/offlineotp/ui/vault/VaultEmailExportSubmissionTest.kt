package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.*
import com.fairuniversal.offlineotp.ui.portable.PlaintextExportPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultEmailExportSubmissionTest {
    private fun controller(operation: String = "fairEmailExportSelect") = PortableVaultController().also {
        it.openEmailExport(operation, listOf(PortableEmailExportChoice(1, "issuer", "label"),
            PortableEmailExportChoice(3, "other", "account")), 9, 7)
    }
    @Test fun initiallySelectedAndDuplicateSubmissionBlocked() {
        for (operation in listOf("fairEmailExportSelect", "thunderbirdExportSelect")) {
            val c = controller(operation)
            val request = checkNotNull(c.beginEmailExport(9, listOf("1", "3"), 7, true))
            assertEquals(listOf("1", "3"), request.indices)
            assertTrue(c.emailExportSurface().busy)
            assertEquals(null, c.beginEmailExport(9, listOf("1", "3"), 7, true))
            assertTrue(c.completeEmailExport(request, true, null, 9, 7, true).closeSurface)
            assertFalse(c.completeEmailExport(request, true, null, 9, 7, true).accepted)
        }
    }
    @Test fun selectionTransfersToSnapshotBoundPlaintextConsentExactlyOnce() {
        for ((operation, kind) in listOf("fairEmailExportSelect" to PlaintextExportKind.EMAIL,
                "thunderbirdExportSelect" to PlaintextExportKind.THUNDERBIRD)) {
            val c = controller(operation)
            val request = checkNotNull(c.beginEmailExport(9, listOf("1", "3"), 7, true))
            val consent = checkNotNull(c.confirmEmailExportSelection(request, 9, 7, true))
            assertEquals(kind, consent.kind)
            assertEquals(2, consent.count)
            assertEquals(PlaintextExportPhase.CONFIRM, consent.phase)
            assertEquals(null, c.confirmEmailExportSelection(request, 9, 7, true))
            assertFalse(c.completeEmailExport(request, true, null, 9, 7, true).accepted)
            var prepares = 0
            val port = object : PlaintextExportHandoffPort {
                override fun generation() = 7L
                override fun revision() = 10L
                override fun authorized() = true
                override fun prepare(): Boolean { prepares++; return true }
                override fun handoff(): Boolean = error("stale selection handed off")
                override fun release() {}
            }
            assertFalse(consent.execute(port).handedOff)
            assertEquals(0, prepares)
        }
    }
    @Test fun revisionAndRevocationBlockSelectionTransferBeforeDisclosure() {
        for (mode in 0..2) {
            val c = controller()
            val request = checkNotNull(c.beginEmailExport(9, listOf("1", "3"), 7, true))
            assertEquals(null, c.confirmEmailExportSelection(request, if (mode == 0) 10 else 9,
                if (mode == 1) 8 else 7, mode != 2))
        }
    }
    @Test fun rejectsInvalidEmptyDuplicateOrIneligibleSelection() {
        for (selection in listOf("", "1,1", "1,no", "2", "-1", "9223372036854775808")) {
            val c = controller()
            c.replaceDraft(mapOf("selectedIndices" to selection))
            assertEquals(null, c.beginEmailExport(9, listOf("1", "3"), 7, true))
            assertTrue(c.submitError.isNotEmpty())
        }
        assertEquals(null, controller().beginEmailExport(9, listOf("1"), 7, true))
    }
    @Test fun changedRevisionSessionAndAuthorizationRejectAdmission() {
        assertEquals(null, controller().beginEmailExport(10, listOf("1", "3"), 7, true))
        assertEquals(null, controller().beginEmailExport(9, listOf("1", "3"), 8, true))
        assertEquals(null, controller().beginEmailExport(9, listOf("1", "3"), 7, false))
    }
    @Test fun changedRevisionPreventsDeliveryAndFailureAllowsRetry() {
        val c = controller()
        val request = checkNotNull(c.beginEmailExport(9, listOf("1", "3"), 7, true))
        assertFalse(c.completeEmailExport(request, true, null, 10, 7, true).closeSurface)
        val retry = checkNotNull(c.beginEmailExport(9, listOf("1", "3"), 7, true))
        assertFalse(c.completeEmailExport(retry, false, "Export failed.", 9, 7, true).closeSurface)
        assertEquals("Export failed.", c.submitError)
        assertFalse(c.emailExportSurface().busy)
    }
    @Test fun cancellationAndReopeningRejectOldCompletion() {
        val c = controller()
        val request = checkNotNull(c.beginEmailExport(9, listOf("1", "3"), 7, true))
        c.close()
        c.openEmailExport("fairEmailExportSelect", emptyList(), 9, 7)
        assertFalse(c.completeEmailExport(request, true, null, 9, 7, true).accepted)
        assertEquals(null, c.beginEmailExport(9, emptyList(), 7, true))
    }
}
