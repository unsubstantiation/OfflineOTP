package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SecurityOperationPresentationTest {
    @Test fun credentialSuccessRefreshesWithoutEncryptionSuccessNotice() {
        val complete = SecurityOperationPresentation.completion(SecurityOperation.CREDENTIALS, SecurityOperationOutcome.SUCCESS, true)
        assertTrue(complete.publishReplacementKey); assertTrue(complete.refreshSettings); assertNull(complete.feedback)
        val noKey = SecurityOperationPresentation.completion(SecurityOperation.CREDENTIALS, SecurityOperationOutcome.SUCCESS, false)
        assertFalse(noKey.publishReplacementKey); assertTrue(noKey.refreshSettings)
    }
    @Test fun encryptionSuccessPublishesOnlyAnAvailableKeyAndShowsSuccess() {
        for (key in listOf(false, true)) {
            val complete = SecurityOperationPresentation.completion(SecurityOperation.ENCRYPTION, SecurityOperationOutcome.SUCCESS, key)
            assertEquals(key, complete.publishReplacementKey); assertFalse(complete.refreshSettings)
            assertEquals(SecurityOperationText.SUCCESS, complete.feedback)
        }
    }
    @Test fun everyFailureSuppressesKeyPublicationAndMapsFeedback() {
        for (operation in SecurityOperation.entries) for (outcome in SecurityOperationOutcome.entries.filter { it != SecurityOperationOutcome.SUCCESS }) {
            val complete = SecurityOperationPresentation.completion(operation, outcome, true)
            assertFalse(complete.publishReplacementKey); assertFalse(complete.refreshSettings)
            assertEquals(if (operation == SecurityOperation.ENCRYPTION && outcome == SecurityOperationOutcome.BACKUP_FAILURE)
                SecurityOperationText.BACKUP_FAILED else SecurityOperationText.FAILED, complete.feedback)
        }
    }
}
