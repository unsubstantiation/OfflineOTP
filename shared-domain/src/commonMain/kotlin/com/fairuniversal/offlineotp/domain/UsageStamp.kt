package com.fairuniversal.offlineotp.domain

/**
 * The usage-stamp rules both clients apply when an entry is used or imported: one owner, so a copy
 * on the phone and a copy on the desktop end up with the same last-used stamp and the same usage
 * counter.
 *
 * The JVM model helper (`EntryUsage` in `:jvm-adapters`) and the portable document commit
 * ([EntryCommitAdmission]) both take their decisions from here. A stamp is milliseconds since the
 * epoch and never negative; a usage frequency that is negative or already at [Long.MAX_VALUE]
 * cannot advance, and such an entry refuses the whole stamp rather than writing half of one.
 */
object UsageStamp {
    /** Wall-clock stamps are milliseconds since the epoch and never negative. */
    fun isValidStamp(now: Long): Boolean = now >= 0L

    /** The incremented usage frequency, or null when the stored counter cannot advance. */
    fun nextFrequency(current: Long): Long? =
        if (current < 0L || current >= Long.MAX_VALUE) null else current + 1
}
