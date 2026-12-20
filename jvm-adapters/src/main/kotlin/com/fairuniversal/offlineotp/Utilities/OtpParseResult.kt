package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.EntryRecordAlgorithm
import com.fairuniversal.offlineotp.domain.EntryRecordKind


/** No input strings, seeds, or provider exception messages in error values. */
enum class OtpParseError {
    INPUT_TOO_LONG, INVALID_URI, UNSUPPORTED_TYPE, DUPLICATE_PARAMETER,
    MISSING_SECRET, INVALID_SECRET, MISSING_COUNTER, INVALID_NUMBER,
    INVALID_PARAMETERS, INVALID_ALGORITHM, TEXT_TOO_LONG
}


/** Closed result of parsing an `otpauth://` URI. */
sealed class OtpParseResult {
    class Success(val value: ValidatedOtp) : OtpParseResult() {
        override fun toString(): String = "OtpParseResult.Success(redacted)"
    }
    data class Failure(val error: OtpParseError) : OtpParseResult()
}

/**
 * Immutable metadata and an owned seed; deliberately NOT a data class.
 * No seed-based equality/hash, generated copy/component methods or serialization.
 * Consumers copy the seed into their own model, then close this value best-effort.
 */
class ValidatedOtp private constructor(
    val kind: EntryRecordKind,
    secret: ByteArray,
    val period: Int,
    val digits: Int,
    val counter: Long,
    val issuer: String,
    val label: String,
    val algorithm: EntryRecordAlgorithm
) : AutoCloseable {
    private val seed: ByteArray = secret.also {
        require(it.isNotEmpty() && it.size <= InputPolicy.MAX_SECRET_BYTES)
    }.copyOf()
    private var closed = false

    init {
        try {
            // A standalone note is never an otpauth URI or a validated OTP.
            require(kind in listOf(EntryRecordKind.TOTP, EntryRecordKind.HOTP, EntryRecordKind.MOTP, EntryRecordKind.STEAM))
            // Validate owned snapshots, not mutable caller storage after copying it.
            require(kind != EntryRecordKind.MOTP || (seed.size % 2 == 0 && seed.all {
                val c = it.toInt()
                c in 48..57 || c in 65..70 || c in 97..102
            }))
            InputPolicy.tokenParameters(period, digits, counter)
            require(kind != EntryRecordKind.STEAM || digits == 5)
            InputPolicy.text(issuer, InputPolicy.MAX_TEXT_CHARS)
            InputPolicy.text(label, InputPolicy.MAX_TEXT_CHARS)
        } catch (invalid: IllegalArgumentException) {
            seed.fill(0)
            throw invalid
        }
    }

    @Synchronized
    fun copySecret(): ByteArray {
        check(!closed) { "OTP value already closed" }
        return seed.copyOf()
    }

    @Synchronized
    override fun close() {
        seed.fill(0)
        closed = true
    }

    override fun toString(): String = "ValidatedOtp(redacted)"

    companion object {
        // Only the parser needs this builder; constructor rechecks invariants too. Kept
        // @JvmSynthetic: it is part of the Kotlin-only core API, not the Java-visible surface.
        @JvmSynthetic
        fun create(
            kind: EntryRecordKind, secret: ByteArray, period: Int, digits: Int, counter: Long,
            issuer: String, label: String, algorithm: EntryRecordAlgorithm
        ): ValidatedOtp = ValidatedOtp(kind, secret, period, digits, counter, issuer, label, algorithm)
    }
}
