package com.fairuniversal.offlineotp.domain

/** Raw hardware identity, never a truncated display label or a list position. */
data class OathCredentialIdentity(
    val deviceID: String, val rawID: String?, val account: String,
    val issuer: String?, val type: Long, val period: Long
) {
    override fun toString() = "OathCredentialIdentity(redacted)"
}

class OathCodeValidity(val expiresAtSeconds: Double)

/** Portable decisions only; native SDK calls and wall-clock acquisition belong to the bridge. */
class OathOperationPolicy {
    fun permitsCalculation(period: Long, counterConsent: Boolean): Boolean =
        period in 1L..PortableInputLimits.MAX_PERIOD_SECONDS.toLong() || (period == 0L && counterConsent)

    /** Native SDKs may report a fractional floating-point period; only portable whole seconds are admitted. */
    fun validTimeBasedPeriod(periodSeconds: Double): Boolean =
        periodSeconds.isFinite() && periodSeconds >= 1.0 &&
            periodSeconds <= PortableInputLimits.MAX_PERIOD_SECONDS.toDouble() &&
            periodSeconds.toLong().toDouble() == periodSeconds

    /** -1 means absent or ambiguous; never pick an arbitrary credential after reconnect. */
    fun uniqueMatch(selected: OathCredentialIdentity, candidates: List<OathCredentialIdentity>): Int {
        var match = -1
        for ((index, candidate) in candidates.withIndex()) {
            if (candidate == selected) {
                if (match != -1) return -1
                match = index
            }
        }
        return match
    }

    /** Seconds since Unix epoch, preserving native Date precision without integer conversion. */
    fun codeValidity(otp: String, period: Long, requested: Double, validUntil: Double, now: Double): OathCodeValidity? {
        if (otp.length !in 6..8 || otp.any { it !in '0'..'9' } ||
            period !in 0L..PortableInputLimits.MAX_PERIOD_SECONDS.toLong() ||
            !requested.isFinite() || !now.isFinite()) return null
        val end = if (period == 0L) requested + 30.0 else validUntil
        if (!end.isFinite() || end <= now || (period != 0L && end > requested + period)) return null
        return OathCodeValidity(end)
    }
}
