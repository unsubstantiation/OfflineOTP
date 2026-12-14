package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackupFeedbackPresentationTest {
    @Test fun cancellationNeverBecomesFailureAndRestoreFollowupSuppressesOnlySuccess() {
        for (showSuccess in listOf(false, true)) {
            assertNull(BackupFeedbackPresentation.completion(BackupFeedbackOutcome.CANCELLED,
                showSuccess, "ignored", "saved", "failed"))
            val failure = assertNotNull(BackupFeedbackPresentation.completion(BackupFeedbackOutcome.FAILED,
                showSuccess, "safe detail", "saved", "failed"))
            assertFalse(failure.success); assertEquals("safe detail", failure.message)
            val success = BackupFeedbackPresentation.completion(BackupFeedbackOutcome.SUCCEEDED,
                showSuccess, "ignored", "saved", "failed")
            if (showSuccess) {
                assertNotNull(success); assertTrue(success.success); assertEquals("saved", success.message)
            } else assertNull(success)
        }
    }
    @Test fun missingFailureUsesTranslatedFallbackAndDiagnosticsAreRedacted() {
        for (reported in listOf(null, "", "  \n")) {
            val notice = assertNotNull(BackupFeedbackPresentation.completion(BackupFeedbackOutcome.FAILED,
                true, reported, "translated saved", "translated failed"))
            assertEquals("translated failed", notice.message)
            assertEquals("BackupFeedbackNotice(redacted)", notice.toString())
        }
    }
}
