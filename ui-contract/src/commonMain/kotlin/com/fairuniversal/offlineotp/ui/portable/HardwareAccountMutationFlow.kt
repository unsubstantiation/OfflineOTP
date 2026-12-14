package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.OathRenamePolicy

enum class HardwareMutationAdmission { ACCEPTED, REVOKED, INVALID_NAME }

interface HardwareAccountMutationPort {
    fun generation(): Long
    fun accountRevision(): Long
    fun authorized(): Boolean
    fun dismissConsent()
    fun retireAccounts()
}

/** Account-bound, one-use mutation sequencing. No PIN or device is retained by common state.
 * Callbacks run on the UI executor. Retire selection before transport starts, even if the
 * device later reports an uncertain completion. Native code owns transport and cancellation.
 */
class HardwareAccountMutationFlow(
    val operation: HardwareOathOperation,
    private val counterBased: Boolean,
    private val period: Long,
    private val port: HardwareAccountMutationPort
) {
    init { require(operation != HardwareOathOperation.READ) }
    private val generation = port.generation()
    private val revision = port.accountRevision()
    private var closed = false
    private var submitting = false

    fun submit(issuer: String = "", name: String = "", execute: () -> Unit): HardwareMutationAdmission {
        if (closed || submitting) return HardwareMutationAdmission.REVOKED
        submitting = true
        try {
            val valid = try {
                port.authorized() && port.accountRevision() == revision && port.generation() == generation && !closed
            } catch (_: Exception) { false }
            if (!valid) return HardwareMutationAdmission.REVOKED
            val validName = operation != HardwareOathOperation.RENAME ||
                OathRenamePolicy().names(counterBased, period, issuer, name) != null
            // Consume before native callbacks, including dismissal/disposal callbacks.
            closed = true
            port.dismissConsent()
            if (!validName) return HardwareMutationAdmission.INVALID_NAME
            // Dismissal may revoke the session. It cannot lend this request to a new session.
            if (port.generation() != generation || port.accountRevision() != revision) return HardwareMutationAdmission.REVOKED
            port.retireAccounts()
            if (port.generation() != generation) return HardwareMutationAdmission.REVOKED
            execute()
            return HardwareMutationAdmission.ACCEPTED
        } finally { submitting = false }
    }

    fun close() { closed = true }

    fun completionMessage(success: Boolean, done: String, uncertain: String): String =
        HardwareOathOperationPolicy.completion(operation, if (success) null else uncertain, true,
            done, done, "", "").message
}
