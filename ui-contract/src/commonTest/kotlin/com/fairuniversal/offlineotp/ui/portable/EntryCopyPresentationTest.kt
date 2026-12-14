package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EntryCopyPresentationTest {
    @Test fun copyCommandsUseTheSameCatalogueAsTheirPickerRows() {
        val words = VaultOperationStrings(note = "N", publicKey = "PUB", privateKey = "PRIV",
            sshPassword = "SSH", incomingPassword = "IN", outgoingPassword = "OUT",
            password = "PASS", userName = "USER")
        val expected = mapOf("copyNote" to "N", "copyPublic" to "PUB", "copyPrivate" to "PRIV",
            "copySshPassword" to "SSH", "copyImapPassword" to "IN", "copySmtpPassword" to "OUT",
            "copyPassword" to "PASS", "copyEntryPassword" to "PASS", "copyUsername" to "USER")
        for ((command, label) in expected) assertEquals(label, EntryCopyPresentation.label(command, words))
        assertNull(EntryCopyPresentation.label("unexpected", words))
        assertNull(EntryCopyPresentation.label("copy", words)) // token copy has its own timed protocol
    }
    @Test fun sharedCompletionSelectsFeedbackAndOnlySuccessfulCopiesMayMinimize() {
        val words = VaultOperationStrings(noCopyableValue = "none", clipboardUnavailable = "clipboard")
        val controller = VaultControllerStrings(copiedToClipboard = "copied", copyNotSaved = "not-saved")
        val expected = mapOf(EntryCopyOutcome.COPIED to "copied", EntryCopyOutcome.UNAVAILABLE to "none",
            EntryCopyOutcome.SAVE_FAILED to "not-saved", EntryCopyOutcome.CLIPBOARD_FAILED to "clipboard")
        for ((outcome, message) in expected) for (minimize in listOf(false, true)) {
            val result = EntryCopyPresentation.complete(outcome, minimize, words, controller)
            assertEquals(message, result.message)
            assertEquals(minimize && outcome == EntryCopyOutcome.COPIED, result.minimize)
        }
    }
    @Test fun clipboardFeedbackUsesCommonWordingAndRejectsInvalidExpiryClaims() {
        val words = VaultOperationStrings(copyConfirmed = { label, seconds -> "$label:$seconds" },
            copyConfirmedWithoutExpiry = "copied")
        assertEquals("password:30", EntryCopyPresentation.confirmation("password", 30.0, words))
        for (seconds in listOf(Double.NaN, Double.POSITIVE_INFINITY, -1.0, 0.0))
            assertEquals("copied", EntryCopyPresentation.confirmation("password", seconds, words))
    }
    @Test fun recoveryAndIdentityLabelsAreLocalizable() {
        val words = VaultOperationStrings(noValueToCopy = { "missing:$it" }, outgoingPasswordAt = { "identity:$it" })
        assertEquals("missing:secret", EntryCopyPresentation.unavailable("secret", words))
        assertEquals("identity:3", EntryCopyPresentation.outgoingLabel(3, words))
    }
}
