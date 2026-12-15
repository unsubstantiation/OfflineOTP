package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.OtpTiming

/** Common card decisions. Native adapters provide entry facts, cached codes and capabilities only. */
object VaultCardPolicy {
    fun isOtp(kind: String): Boolean = kind in setOf("TOTP", "HOTP", "MOTP", "STEAM")
    fun pinRequired(kind: String, hasPin: Boolean): Boolean = kind == "MOTP" && !hasPin
    fun hasCode(kind: String, codeAvailable: Boolean, requiresPin: Boolean): Boolean = isOtp(kind) && codeAvailable && !requiresPin
    fun previousAllowed(kind: String, enabled: Boolean, revealed: Boolean): Boolean =
        enabled && revealed && kind in setOf("TOTP", "STEAM")
    fun canStep(kind: String, revealed: Boolean): Boolean = kind == "HOTP" && revealed
    fun customPeriod(kind: String, period: Int): Boolean =
        PortableCodeFormat.stepSeconds(kind, period)?.let { it != OtpTiming.PERIOD_SECONDS } ?: false
    fun showCountdown(kind: String, period: Int, individual: Boolean, revealed: Boolean, hideWhenMasked: Boolean): Boolean =
        PortableCodeFormat.stepSeconds(kind, period) != null && (individual || customPeriod(kind, period)) && (!hideWhenMasked || revealed)
    fun copyable(kind: String, codeAvailable: Boolean, tokenCopyable: Boolean, noteAvailable: Boolean, sshMaterialAvailable: Boolean): Boolean = when (kind) {
        "NOTE" -> noteAvailable
        "SSH_KEY" -> sshMaterialAvailable
        else -> codeAvailable && tokenCopyable
    }
    fun subtitle(issuer: String, label: String, revealed: Boolean): String =
        if (revealed && issuer.isNotEmpty() && label.isNotEmpty()) label else ""
    fun counterLabel(kind: String, counter: Long, revealed: Boolean): String = if (canStep(kind, revealed)) counter.toString() else ""
    fun metadata(kind: String, secondsLeft: Int, countdown: Boolean, revealed: Boolean, counter: Long): String = buildString {
        append(kind)
        if (isOtp(kind) && countdown && secondsLeft > 0) append(" · ${secondsLeft}s")
        if (canStep(kind, revealed)) append(CardMetadataStrings.counterSegment(counter))
    }
}
