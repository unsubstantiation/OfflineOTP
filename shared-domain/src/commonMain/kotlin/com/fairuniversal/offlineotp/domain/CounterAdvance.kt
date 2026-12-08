package com.fairuniversal.offlineotp.domain

/** The single HOTP advance rule and ceiling, shared by native engine and common proposal staging.
 * Counters are signed 64-bit legacy values; [Long.MAX_VALUE] itself is not a valid stored counter.
 */
object CounterAdvance {
    const val MAX_COUNTER: Long = Long.MAX_VALUE - 1

    /** Next counter after `current`, or null at the ceiling or for an out-of-range value. */
    fun next(current: Long): Long? = if (current < 0L || current >= MAX_COUNTER) null else current + 1

    /**
     * Whether [text] may be saved as an HOTP counter.
     *
     * One rule for every host that asks the question. It used to be two: the phone required a
     * non-empty string parsed by `toLong`, the desktop trimmed first — so `" 42"` was refused on
     * one build and accepted on the other — and the phone paraphrased the ceiling as
     * `0 until Long.MAX_VALUE` while the desktop asked [MAX_COUNTER]. Surrounding whitespace is
     * not part of a number a person typed, and the ceiling is the value [next] can still advance
     * from, so the accepted form is: trim, then digits, then range.
     *
     * Digits and nothing else, because that is also what makes the rule identical on every Kotlin
     * target: `String.toLongOrNull` follows the platform's number grammar, so a rule that leaned on
     * it alone would read Arabic-Indic digits on the JVM and refuse them on Kotlin/Native. A counter
     * is a typed ASCII integer, so the characters are checked before the number is.
     */
    fun isValidText(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_DIGITS) return false
        if (trimmed.any { it !in '0'..'9' }) return false
        return trimmed.toLongOrNull()?.let(::isValidValue) == true
    }

    /**
     * Whether [counter] may be stored: the unit [isValidText] is written in terms of.
     *
     * [MAX_COUNTER] itself is accepted — it is the value a chip stops at, and [next] refusing to
     * advance from it is what "stop" means. The phone's dialog accepted it and the desktop's
     * submitted value did not, so the same typed counter was saved on one build and dropped on the
     * other after the dialog had already closed.
     */
    fun isValidValue(counter: Long): Boolean = counter in 0L..MAX_COUNTER

    /** Digits in [MAX_COUNTER]; a longer string cannot fit a stored counter anyway. */
    private const val MAX_DIGITS = 19
}
