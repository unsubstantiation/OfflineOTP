package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CredentialExportChecklistTest {
    private val words = VaultOperationStrings(exportFairEmail = "email", exportThunderbirdCsv = "thunderbird",
        emailExportWarning = "email warning", thunderbirdExportWarning = "csv warning", chooseExportFile = "file",
        exportFairEmailAction = "export email", exportThunderbirdAction = "export csv", cancel = "cancel",
        emailAccountFallback = "email fallback", credentialFallback = "credential fallback")

    @Test fun oneChecklistOwnsWarningsButtonsAndDestinationStageAcrossHosts() {
        for ((operation, title, warning) in listOf(
            Triple("fairEmailExportSelect", "email", "email warning"),
            Triple("thunderbirdExportSelect", "thunderbird", "csv warning"))) {
            val file = CredentialExportChecklist.describe(operation, true, words)
            val export = CredentialExportChecklist.describe(operation, false, words)
            assertEquals(title, file.title); assertEquals(file.title, export.title)
            assertEquals(warning, file.message); assertEquals(file.message, export.message)
            assertEquals("file", file.confirmLabel)
            assertEquals(if (operation == "fairEmailExportSelect") "export email" else "export csv", export.confirmLabel)
            assertEquals("cancel", file.dismissLabel); assertEquals(file.dismissLabel, export.dismissLabel)
        }
        assertFailsWith<IllegalArgumentException> { CredentialExportChecklist.describe("unknown", true, words) }
    }
    @Test fun defaultSelectionIsOneExplicitPolicyAndEmptyCandidateListsRemainEmpty() {
        assertEquals(setOf(0, 1, 2), CredentialExportChecklist.initialSelection(3))
        assertTrue(CredentialExportChecklist.initialSelection(0).isEmpty())
        assertTrue(CredentialExportChecklist.initialSelection(-1).isEmpty())
        val controller = PortableVaultController()
        controller.openEmailExport("fairEmailExportSelect", listOf(PortableEmailExportChoice(4, "issuer", "account")), 1, 7)
        assertEquals("4", controller.draftSnapshot()["selectedIndices"])
        assertTrue(controller.emailExportSurface().sections.flatMap { it.rows }.single().checked)
    }
    @Test fun candidateNamesUseCommonSanitizationAndFallback() {
        assertEquals("bank — alice", CredentialExportChecklist.label("fairEmailExportSelect", "bank", "alice", words))
        assertEquals("bank", CredentialExportChecklist.label("fairEmailExportSelect", "bank", "bank", words))
        val sanitized = CredentialExportChecklist.label("thunderbirdExportSelect", "bank\u202E", "alice\nother", words)
        assertFalse(sanitized.contains('\u202E')); assertFalse(sanitized.contains('\n'))
        assertEquals("email fallback", CredentialExportChecklist.label("fairEmailExportSelect", "", "", words))
        assertEquals("credential fallback", CredentialExportChecklist.label("thunderbirdExportSelect", "", "", words))
    }
}
