package com.fairuniversal.offlineotp.domain

/** Only primitive operations cross the platform boundary; protocol decisions stay in Kotlin. */
interface OtpCrypto {
    fun hmac(algorithm: EntryRecordAlgorithm, key: ByteArray, message: ByteArray): ByteArray
}

/** Stateless RFC 4226/6238, Steam and legacy mOTP implementation, with an explicit clock. */
class OtpEngine(private val crypto: OtpCrypto) {
    fun hotp(secret: ByteArray, counter: Long, digits: Int, algorithm: EntryRecordAlgorithm): String {
        EntryParameters.validate(30, digits, counter)
        return decimal(truncate(secret, counter, algorithm), digits)
    }

    private fun decimal(value: Int, digits: Int): String {
        var divisor = 1L
        repeat(digits) { divisor *= 10 }
        return (value.toLong() % divisor).toString().padStart(digits, '0')
    }

    fun totp(secret: ByteArray, period: Int, unixTime: Long, digits: Int,
        algorithm: EntryRecordAlgorithm, offset: Int = 0): String {
        EntryParameters.validate(period, digits, 0)
        return decimal(truncate(secret, step(unixTime, period, offset), algorithm), digits)
    }

    fun steam(secret: ByteArray, period: Int, unixTime: Long, digits: Int,
        algorithm: EntryRecordAlgorithm, offset: Int = 0): String {
        EntryParameters.validate(period, digits, 0)
        require(digits == 5)
        var value = truncate(secret, step(unixTime, period, offset), algorithm)
        return buildString { repeat(digits) { append(STEAM[value % STEAM.length]); value /= STEAM.length } }
    }

    fun motp(pin: String, secret: String, unixTime: Long, offset: Int = 0): String {
        require(pin.length <= OtpInputLimits.MAX_PIN_CHARS && secret.length <= 2048)
        val message = (step(unixTime, 10, offset).toString() + secret + pin).encodeToByteArray()
        val digest = try { LegacyMotpDigest.digest(message) } finally { message.fill(0) }
        return try {
            check(digest.size == 16) { "Invalid digest result" }
            buildString { for (i in 0..2) { val b = digest[i].toInt() and 255; append(HEX[b ushr 4]); append(HEX[b and 15]) } }
        } finally { digest.fill(0) }
    }

    /** Full shared record interpretation, including PINREQ and explicit non-OTP rejection. */
    fun code(record: EntryRecord, unixTime: Long): String {
        val p = record.parameters
        require(p.kind in listOf(EntryRecordKind.TOTP, EntryRecordKind.HOTP, EntryRecordKind.STEAM, EntryRecordKind.MOTP))
        val secret = InterchangeEncoding.unbase32(record.encodedPayload)
        return try {
            when (p.kind) {
                EntryRecordKind.TOTP -> totp(secret, p.period, unixTime, p.digits, p.algorithm)
                EntryRecordKind.HOTP -> hotp(secret, p.counter, p.digits, p.algorithm)
                EntryRecordKind.STEAM -> steam(secret, p.period, unixTime, p.digits, p.algorithm)
                EntryRecordKind.MOTP -> {
                    val pin = (record.field("pin") as? EntryText)?.value ?: ""
                    if (pin.isEmpty()) "PINREQ" else motp(pin, secret.decodeToString(throwOnInvalidSequence = true), unixTime)
                }
                else -> throw IllegalArgumentException("Not an OTP entry")
            }
        } finally { secret.fill(0) }
    }

    private fun step(time: Long, period: Int, offset: Int): Long {
        val step = time / period
        require(offset <= 0 || step <= Long.MAX_VALUE - offset)
        require(offset >= 0 || step >= Long.MIN_VALUE - offset)
        return step + offset
    }

    private fun truncate(secret: ByteArray, counter: Long, algorithm: EntryRecordAlgorithm): Int {
        require(secret.isNotEmpty() && secret.size <= 2048)
        val message = ByteArray(8) { i -> (counter ushr (56 - i * 8)).toByte() }
        val digest = try { crypto.hmac(algorithm, secret, message) } finally { message.fill(0) }
        return try {
            val expected = when (algorithm) { EntryRecordAlgorithm.SHA1 -> 20; EntryRecordAlgorithm.SHA256 -> 32; EntryRecordAlgorithm.SHA512 -> 64 }
            check(digest.size == expected) { "Invalid HMAC result" }
            val offset = digest.last().toInt() and 15
            ((digest[offset].toInt() and 127) shl 24) or ((digest[offset + 1].toInt() and 255) shl 16) or
                ((digest[offset + 2].toInt() and 255) shl 8) or (digest[offset + 3].toInt() and 255)
        } finally { digest.fill(0) }
    }

    private companion object {
        const val STEAM = "23456789BCDFGHJKMNPQRTVWXY"
        const val HEX = "0123456789abcdef"
    }
}
