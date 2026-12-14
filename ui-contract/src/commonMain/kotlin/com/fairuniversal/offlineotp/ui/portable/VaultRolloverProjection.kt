package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.OtpTiming

/** Clock-derived presentation only: no token, entry, session or scheduling authority. */
data class VaultRolloverState(val progress: Float, val expiring: Boolean)

object VaultRolloverProjection {
    fun project(nowMillis: Long, hasEntries: Boolean, warningMillis: Long): VaultRolloverState {
        if (!hasEntries) return VaultRolloverState(0f, false)
        val period = OtpTiming.periodMillis()
        val elapsed = ((nowMillis % period) + period) % period
        val remaining = period - elapsed
        return VaultRolloverState((remaining.toFloat() / period).coerceIn(0f, 1f),
            warningMillis > 0 && remaining <= warningMillis)
    }
}
