package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EncryptionAuthenticationFlowTest {
    @Test fun requestIsSingleUseAndDuplicateResultsCannotReadKeys() {
        val flow = EncryptionAuthenticationFlow()
        assertTrue(flow.begin(4)); assertFalse(flow.begin(4))
        val decision = flow.consume(EncryptionAuthenticationResult.OK, true, 4, true)
        assertTrue(decision.readKey); assertEquals(4L, decision.generation)
        assertFalse(flow.consume(EncryptionAuthenticationResult.OK, true, 4, true).readKey)
    }
    @Test fun cancellationIsSilentFailureHasSemanticFeedbackAndBothConsume() {
        val flow = EncryptionAuthenticationFlow()
        flow.begin(1)
        val canceled = flow.consume(EncryptionAuthenticationResult.CANCELED, false, 1, true)
        assertFalse(canceled.readKey); assertNull(canceled.feedback)
        flow.begin(1)
        val failed = flow.consume(EncryptionAuthenticationResult.FAILED, true, 1, true)
        assertFalse(failed.readKey); assertEquals(SecurityOperationText.AUTH_FAILED, failed.feedback)
        flow.begin(1)
        assertEquals(SecurityOperationText.AUTH_FAILED, flow.consume(EncryptionAuthenticationResult.OK, false, 1, true).feedback)
    }
    @Test fun restoreRequiresMatchingSessionAndTeardownIsTerminal() {
        val flow = EncryptionAuthenticationFlow()
        flow.restore(1, 2); assertEquals(-1L, flow.pendingGeneration)
        flow.restore(2, 2); assertEquals(2L, flow.pendingGeneration)
        flow.close(); assertEquals(-1L, flow.pendingGeneration)
        flow.restore(2, 2); assertFalse(flow.begin(2))
        assertFalse(flow.consume(EncryptionAuthenticationResult.OK, true, 2, true).readKey)
    }
    @Test fun staleOrUnauthorizedResultsNeverReadKeysOrPublishFeedback() {
        for (authorized in listOf(false, true)) {
            val flow = EncryptionAuthenticationFlow(); flow.begin(1)
            val result = flow.consume(EncryptionAuthenticationResult.OK, true, if (authorized) 2 else 1, authorized)
            assertFalse(result.readKey); assertNull(result.feedback)
        }
    }
    @Test fun failedLaunchCanRetryAndOnlyExpectedTargetWithKeyIsAccepted() {
        val flow = EncryptionAuthenticationFlow(); flow.begin(1); flow.launchFailed()
        assertTrue(flow.begin(1))
        assertTrue(flow.validKeyResult("PASSWORD", true))
        assertFalse(flow.validKeyResult("PASSWORD", false))
        assertFalse(flow.validKeyResult("KEYSTORE", true))
        assertFalse(flow.validKeyResult("invalid", true))
        assertFalse(flow.validKeyResult(null, true))
    }
}
