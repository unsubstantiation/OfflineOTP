package com.fairuniversal.offlineotp.ui.portable

/** Native transports report facts; this owner selects all OATH completion/cancellation messages. */
enum class HardwareOperationOutcome { SUCCESS, NO_KEY, CANCELED, FAILED, START_FAILED, INACTIVE }

object HardwareOperationPresentation {
    fun interruption(operation: HardwareOathOperation, counterBased: Boolean,
                     words: VaultHardwareStrings = VaultHardwareStrings()): String? = when (operation) {
        HardwareOathOperation.RENAME -> words.renameUncertain
        HardwareOathOperation.DELETE -> words.deleteUncertain
        HardwareOathOperation.READ -> if (counterBased) words.hotpUncertain else null
    }

    fun completion(operation: HardwareOathOperation, outcome: HardwareOperationOutcome, accountsEmpty: Boolean,
                   words: VaultHardwareStrings = VaultHardwareStrings(), counterBased: Boolean = false): String? {
        val error = when (outcome) {
            HardwareOperationOutcome.SUCCESS -> null
            HardwareOperationOutcome.NO_KEY -> words.noKeyFound
            HardwareOperationOutcome.CANCELED -> interruption(operation, counterBased, words) ?: words.operationCanceled
            HardwareOperationOutcome.FAILED -> interruption(operation, counterBased, words) ?: words.oathOperationFailed
            HardwareOperationOutcome.START_FAILED -> words.operationStartFailed
            HardwareOperationOutcome.INACTIVE -> words.resultInactive
        }
        return HardwareOathOperationPolicy.completion(operation, error, accountsEmpty, words.renameDone,
            words.deleteDone, words.oathEmpty, "").message.ifEmpty { null }
    }

    fun copied(codeAvailable: Boolean, clipboardAccepted: Boolean,
               words: VaultHardwareStrings = VaultHardwareStrings()): String = when {
        !codeAvailable -> words.codeExpired
        !clipboardAccepted -> words.clipboardUnavailable
        else -> words.codeCopied
    }
}
