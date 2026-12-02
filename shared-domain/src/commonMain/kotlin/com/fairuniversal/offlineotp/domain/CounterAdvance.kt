package com.fairuniversal.offlineotp.domain

/** The single HOTP advance rule and ceiling, shared by native engine and common proposal staging.
 * Counters are signed 64-bit legacy values; [Long.MAX_VALUE] itself is not a valid stored counter.
 */
object CounterAdvance {
    const val MAX_COUNTER: Long = Long.MAX_VALUE - 1

    /** Next counter after `current`, or null at the ceiling or for an out-of-range value. */
    fun next(current: Long): Long? = if (current < 0L || current >= MAX_COUNTER) null else current + 1
}
