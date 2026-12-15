package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.OtpTiming

/** Clock-free display policy for validated ASCII OTP values. No native entry or date types. */
object PortableCodeFormat {
    /** The group size a vault uses until the user picks another one (`0` ungrouped, `2`, `3`). */
    const val DEFAULT_GROUP_SIZE = 3

    /** A stored group size is `0`, `2` or `3`; anything else means "never chosen". */
    fun normalizeGroupSize(raw: Int?): Int =
        if (raw != null && (raw == 0 || raw == 2 || raw == 3)) raw else DEFAULT_GROUP_SIZE

    /**
     * Groups [code] in [groupSize]-character chunks **from the right**, so the digits nearest the end
     * of a code land on a chunk boundary.
     *
     * This is the one rule every host shows. It had been three: the phone grouped from the right at
     * the configured size, the Apple host chunked from the left, and the desktop — when the user had
     * never chosen a size — split 6- and 8-digit codes into halves and left every other code alone.
     * One 8-digit code therefore read `12 345 678` on the phone, `123 456 78` on the iPhone and
     * `1234 5678` on a fresh desktop; one Steam code read `7B CDF`, `7BC DF` and `7BCDF`. The
     * configured size is the setting's whole meaning, so the right-aligned rule is the one that
     * survives, and "never chosen" means [DEFAULT_GROUP_SIZE], not a fourth rule.
     */
    fun grouped(code: String, groupSize: Int): String {
        if (groupSize <= 0 || code.length <= groupSize) return code
        val chunks = mutableListOf<String>()
        var end = code.length
        while (end > 0) {
            val start = maxOf(end - groupSize, 0)
            chunks.add(code.substring(start, end))
            end = start
        }
        return chunks.asReversed().joinToString(" ")
    }

    fun spoken(code: String): String = code.toCharArray().joinToString(" ")

    fun remainingDescription(seconds: Int?): String =
        remainingDescriptionWithStrings(seconds, PortableCardStrings())

    fun remainingDescriptionWithStrings(seconds: Int?, strings: PortableCardStrings): String =
        seconds?.let { strings.secondsLeft(it) }.orEmpty()

    fun stepSeconds(kind: String, period: Int): Int? = when (kind) {
        "TOTP", "STEAM" -> period.takeIf { it > 0 }
        "MOTP" -> OtpTiming.MOTP_STEP_SECONDS
        else -> null
    }

    fun secondsRemaining(kind: String, period: Int, unixSeconds: Long): Int? {
        if (period <= 0) return null
        val step = stepSeconds(kind, period) ?: return null
        // Normalized remainder handles clock samples before the Unix epoch too.
        val elapsed = ((unixSeconds % step) + step) % step
        return step - elapsed.toInt()
    }

    fun fractionRemaining(kind: String, period: Int, unixSeconds: Long): Double {
        val remaining = secondsRemaining(kind, period, unixSeconds) ?: return 0.0
        val step = stepSeconds(kind, period) ?: return 0.0
        return (remaining.toDouble() / step).coerceIn(0.0, 1.0)
    }
}

/** Native pasteboards execute this bounded expiry policy; expired results never get copied. */
object PortableClipboardPolicy {
    /** Alias of `ClipboardPolicy.EXPIRY_SECONDS` in `:shared-domain`; one bound for every host. */
    const val expirySeconds: Double = com.fairuniversal.offlineotp.domain.ClipboardPolicy.EXPIRY_SECONDS

    /** NaN/infinite provider timestamps are refused rather than producing unbounded retention. */
    fun expiry(nowEpochSeconds: Double, requestedExpiryEpochSeconds: Double): Double? {
        if (!nowEpochSeconds.isFinite() || !requestedExpiryEpochSeconds.isFinite()) return null
        val expiry = minOf(nowEpochSeconds + expirySeconds, requestedExpiryEpochSeconds)
        return expiry.takeIf { it.isFinite() && it > nowEpochSeconds }
    }
}
