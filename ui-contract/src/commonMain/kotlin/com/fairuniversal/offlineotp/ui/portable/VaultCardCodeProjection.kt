package com.fairuniversal.offlineotp.ui.portable

/**
 * Code-row facts after a host has calculated its token and applied its platform capabilities.
 * This is an ephemeral presentation value: never persist or log it. It has no authority to
 * reveal an entry or perform a vault operation.
 */
class VaultCardCodeFacts(
    val token: String?,
    val previousToken: String?,
    val revealed: Boolean,
    val isOtp: Boolean,
    val pinRequired: Boolean,
    val hasCounter: Boolean,
    /** The host's existing countdown eligibility, including whether timing is available. */
    val countdownEligible: Boolean,
    val progress: Float,
    val remainingSeconds: Int,
    val expiring: Boolean
) {
    override fun toString(): String = "VaultCardCodeFacts(redacted)"
}

/**
 * Shared code-row decisions. Token masking itself remains in [VaultCardContent].
 *
 * A concealed card keeps its masked row so it does not change height when it is revealed. The PIN
 * hint, the countdown and the expiry warning are about a code the card is not showing and nobody can
 * copy yet, so they wait for the reveal.
 */
class VaultCardCodeProjection private constructor(facts: VaultCardCodeFacts) {
    val token: String? = facts.token
    val tokenVisible: Boolean = facts.token != null && facts.revealed
    val previousToken: String? = facts.previousToken.takeIf { tokenVisible }
    val showCodeArea: Boolean = VaultCardContent.showsCodeArea(
        hasCode = facts.token != null, isOtp = facts.isOtp, revealed = facts.revealed,
        pinRequired = facts.pinRequired, hasCounter = facts.hasCounter
    )
    val pinRequired: Boolean = facts.pinRequired && facts.revealed
    val showCountdown: Boolean = facts.countdownEligible && facts.revealed
    val progress: Float = facts.progress
    val remainingSeconds: Int = facts.remainingSeconds
    val expiring: Boolean = facts.expiring && facts.revealed

    override fun toString(): String = "VaultCardCodeProjection(redacted)"

    companion object {
        fun from(facts: VaultCardCodeFacts): VaultCardCodeProjection = VaultCardCodeProjection(facts)
    }
}
