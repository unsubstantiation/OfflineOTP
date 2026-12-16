package com.fairuniversal.offlineotp.ui.portable

interface HardwareCommandAuthority {
    fun generation(): Long
    fun authorized(): Boolean
}

/** Common fail-closed check shared by hardware form owners. */
object HardwareCommandAdmission {
    fun current(port: HardwareCommandAuthority, expectedGeneration: Long): Boolean = try {
        port.authorized() && port.generation() == expectedGeneration
    } catch (_: Exception) { false }
}

class HardwareCommandCompletion(val accepted: Boolean, val clearAccounts: Boolean, val message: String?,
                                val publishCode: Boolean = false)

/** Presentation-executor-confined command lifetime. Native ports own devices, accounts, PINs and
 * cancellation tokens. Tickets prevent a late command from replacing a newer account listing.
 * Mutation admission retires the old listing BEFORE transport: uncertain writes require rereading.
 */
class HardwareOathCommandFlow(private val generation: Long) {
    private var serial = 0L
    private var checking = false
    private var closed = false
    private var operation = HardwareOathOperation.READ
    private var counterBased = false
    var busy: Boolean = false
        private set
    var message: String? = null
        private set
    val retireAccounts: Boolean get() = busy && operation != HardwareOathOperation.READ

    private fun live(port: HardwareCommandAuthority): Boolean =
        HardwareCommandAdmission.current(port, generation) && !closed

    fun begin(port: HardwareCommandAuthority, operation: HardwareOathOperation, counterBased: Boolean,
              counterConsent: Boolean, passwordLength: Int): Long {
        if (closed || checking || busy || serial == Long.MAX_VALUE) return 0L
        if (passwordLength !in 0..PortableInputBounds.MAX_TEXT_CHARS ||
            !HardwareOathOperationPolicy.admitted(operation, false, counterBased, counterConsent)) return 0L
        checking = true
        try {
            if (!live(port)) return 0L
            this.operation = operation; this.counterBased = counterBased
            serial++; busy = true; message = null
            return serial
        } finally { checking = false }
    }

    fun complete(ticket: Long, port: HardwareCommandAuthority, outcome: HardwareOperationOutcome,
                 accountsEmpty: Boolean, nativeError: String?, words: VaultHardwareStrings): HardwareCommandCompletion {
        if (closed || checking || !busy || ticket != serial) return HardwareCommandCompletion(false, false, null)
        checking = true
        try {
            if (!live(port)) {
                busy = false
                message = HardwareOperationPresentation.completion(operation, HardwareOperationOutcome.INACTIVE, true, words, counterBased)
                return HardwareCommandCompletion(false, true, message)
            }
            busy = false
            val mutation = operation != HardwareOathOperation.READ
            message = if (nativeError != null) HardwareOathOperationPolicy.completion(operation, nativeError,
                accountsEmpty, words.renameDone, words.deleteDone, words.oathEmpty, words.oathReady).message
            else HardwareOperationPresentation.completion(operation, outcome, accountsEmpty, words, counterBased)
            val succeeded = outcome == HardwareOperationOutcome.SUCCESS && nativeError == null
            return HardwareCommandCompletion(true, mutation || !succeeded, message, !mutation && succeeded)
        } finally { checking = false }
    }

    fun refuse(reason: String): Boolean {
        if (closed || checking || busy) return false
        message = reason
        return true
    }

    /** Cancellation cannot undo a command already accepted by the hardware. */
    fun close(words: VaultHardwareStrings): String? {
        val interrupted = if (busy) HardwareOperationPresentation.interruption(operation, counterBased, words) else null
        closed = true; busy = false
        return interrupted
    }
}
