package com.fairuniversal.offlineotp.ui.portable

enum class HardwareOathOperation { READ, DELETE, RENAME }
class HardwareOathCompletion(val clearAccounts: Boolean, val message: String)

/** Shared mutation consent and result presentation; device transport/results remain native facts. */
object HardwareOathOperationPolicy {
    fun operation(renaming: Boolean, deleting: Boolean): HardwareOathOperation = when {
        renaming -> HardwareOathOperation.RENAME
        deleting -> HardwareOathOperation.DELETE
        else -> HardwareOathOperation.READ
    }
    fun admitted(operation: HardwareOathOperation, busy: Boolean, counterBased: Boolean, counterConsent: Boolean): Boolean =
        !busy && (operation != HardwareOathOperation.READ || HardwareInteractionPolicy.canCalculate(false, counterBased, counterConsent))

    fun completion(operation: HardwareOathOperation, error: String?, accountsEmpty: Boolean,
                   renameDone: String, deleteDone: String, empty: String, ready: String): HardwareOathCompletion =
        HardwareOathCompletion(operation != HardwareOathOperation.READ,
            error ?: when (operation) {
                HardwareOathOperation.RENAME -> renameDone
                HardwareOathOperation.DELETE -> deleteDone
                HardwareOathOperation.READ -> if (accountsEmpty) empty else ready
            })
}
