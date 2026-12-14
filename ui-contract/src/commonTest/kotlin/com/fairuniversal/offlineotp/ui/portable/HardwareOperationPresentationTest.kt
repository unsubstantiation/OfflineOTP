package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.ui.vault.HardwarePageAction
import kotlin.test.*

class HardwareOperationPresentationTest {
    private val words = VaultHardwareStrings()
    @Test fun interruptionNeverHidesPossibleDeviceMutation() {
        assertEquals(words.renameUncertain, HardwareOperationPresentation.interruption(HardwareOathOperation.RENAME, false, words))
        assertEquals(words.deleteUncertain, HardwareOperationPresentation.interruption(HardwareOathOperation.DELETE, false, words))
        assertEquals(words.hotpUncertain, HardwareOperationPresentation.interruption(HardwareOathOperation.READ, true, words))
        assertNull(HardwareOperationPresentation.interruption(HardwareOathOperation.READ, false, words))
        for (outcome in listOf(HardwareOperationOutcome.FAILED, HardwareOperationOutcome.CANCELED)) {
            assertEquals(words.hotpUncertain, HardwareOperationPresentation.completion(HardwareOathOperation.READ, outcome, false, words, true))
        }
    }
    @Test fun completionSelectsWordsFromSemanticTransportOutcome() {
        assertEquals(words.renameDone, HardwareOperationPresentation.completion(HardwareOathOperation.RENAME, HardwareOperationOutcome.SUCCESS, true, words))
        assertEquals(words.deleteDone, HardwareOperationPresentation.completion(HardwareOathOperation.DELETE, HardwareOperationOutcome.SUCCESS, true, words))
        assertEquals(words.oathEmpty, HardwareOperationPresentation.completion(HardwareOathOperation.READ, HardwareOperationOutcome.SUCCESS, true, words))
        assertNull(HardwareOperationPresentation.completion(HardwareOathOperation.READ, HardwareOperationOutcome.SUCCESS, false, words))
        for (operation in HardwareOathOperation.entries) {
            assertEquals(words.noKeyFound, HardwareOperationPresentation.completion(operation, HardwareOperationOutcome.NO_KEY, true, words))
            assertEquals(words.operationStartFailed, HardwareOperationPresentation.completion(operation, HardwareOperationOutcome.START_FAILED, true, words))
            assertEquals(words.resultInactive, HardwareOperationPresentation.completion(operation, HardwareOperationOutcome.INACTIVE, true, words))
        }
    }
    @Test fun copyStatusDoesNotClaimSuccessForExpiredOrRejectedContent() {
        assertEquals(words.codeExpired, HardwareOperationPresentation.copied(false, true, words))
        assertEquals(words.clipboardUnavailable, HardwareOperationPresentation.copied(true, false, words))
        assertEquals(words.codeCopied, HardwareOperationPresentation.copied(true, true, words))
    }
    @Test fun accountTapsDistinguishCachedCodeFromCounterAdvancement() {
        assertEquals(HardwarePageAction.Command.COPY_CODE, HardwarePageAction.command(HardwarePageAction.Account.ACCOUNT, true, true))
        assertEquals(HardwarePageAction.Command.CONSENT_COUNTER, HardwarePageAction.command(HardwarePageAction.Account.ACCOUNT, true, false))
        assertEquals(HardwarePageAction.Command.CALCULATE, HardwarePageAction.command(HardwarePageAction.Account.ACCOUNT, false, false))
        assertEquals(HardwarePageAction.Command.CONSENT_COUNTER, HardwarePageAction.command(HardwarePageAction.Account.NEXT, true, true))
        assertEquals(HardwarePageAction.Command.IGNORE, HardwarePageAction.command(HardwarePageAction.Account.NEXT, false, true))
        for (counter in listOf(false, true)) for (usable in listOf(false, true)) {
            assertEquals(HardwarePageAction.Command.DELETE, HardwarePageAction.command(HardwarePageAction.Account.DELETE, counter, usable))
            assertEquals(HardwarePageAction.Command.RENAME, HardwarePageAction.command(HardwarePageAction.Account.RENAME, counter, usable))
        }
    }
}
