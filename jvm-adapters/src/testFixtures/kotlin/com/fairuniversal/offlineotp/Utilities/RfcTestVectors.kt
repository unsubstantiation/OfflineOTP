package com.fairuniversal.offlineotp.Utilities

/**
 * RFC 4226 and RFC 6238 published vectors, shared by the :jvm-adapters JVM tests and the Android
 * instrumentation tests (`:app`) through this module's test fixtures. One copy of the published
 * constants so the two hosts cannot drift apart; each host still runs the assertions itself, on
 * its own runtime.
 */
object RfcTestVectors {
    /** RFC 4226 Appendix D seed, "12345678901234567890" as US-ASCII. */
    val secret: ByteArray = "12345678901234567890".toByteArray(Charsets.US_ASCII)

    /** RFC 4226 Appendix D, SHA-1, six digits, counters 0..9. */
    val hotpSha1: List<String> = listOf(
        "755224", "287082", "359152", "969429", "338314",
        "254676", "287922", "162583", "399871", "520489")

    /** RFC 6238 Appendix B, SHA-1, eight digits, 30-second step. */
    val totpSha1: List<Pair<Long, Int>> = listOf(
        59L to 94287082,
        1111111109L to 7081804,
        1111111111L to 14050471,
        1234567890L to 89005924,
        2000000000L to 69279037,
        20000000000L to 65353130)
}
