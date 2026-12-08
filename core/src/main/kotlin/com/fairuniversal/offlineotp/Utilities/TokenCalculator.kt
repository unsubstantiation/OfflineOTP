package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.EntryRecordAlgorithm
import com.fairuniversal.offlineotp.domain.OtpCrypto
import com.fairuniversal.offlineotp.domain.OtpEngine
import com.fairuniversal.offlineotp.domain.OtpTiming
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** JVM compatibility API; token algorithms and parameter policy live in shared-domain. */
object TokenCalculator {
    const val TOTP_DEFAULT_PERIOD = OtpTiming.PERIOD_SECONDS
    const val TOTP_DEFAULT_DIGITS = 6
    const val HOTP_INITIAL_COUNTER = 1
    const val STEAM_DEFAULT_DIGITS = 5
    const val MOTP_STEP_SECONDS = OtpTiming.MOTP_STEP_SECONDS
    enum class HashAlgorithm { SHA1, SHA256, SHA512 }
    @JvmField val DEFAULT_ALGORITHM = HashAlgorithm.SHA1

    private val engine = OtpEngine(object : OtpCrypto {
        override fun hmac(algorithm: EntryRecordAlgorithm, key: ByteArray, message: ByteArray): ByteArray {
            val name = "Hmac" + algorithm.name
            return Mac.getInstance(name).run { init(SecretKeySpec(key, name)); doFinal(message) }
        }
    })
    private fun HashAlgorithm.shared() = EntryRecordAlgorithm.valueOf(name)

    @JvmStatic fun TOTP_RFC6238(secret: ByteArray, period: Int, time: Long, digits: Int, algorithm: HashAlgorithm): Int =
        TOTP_RFC6238(secret, period, time, digits, algorithm, 0)
    @JvmStatic fun TOTP_RFC6238(secret: ByteArray, period: Int, time: Long, digits: Int, algorithm: HashAlgorithm, offset: Int): Int =
        engine.totp(secret, period, time, digits, algorithm.shared(), offset).toInt()
    @JvmStatic fun TOTP_RFC6238(secret: ByteArray, period: Int, digits: Int, algorithm: HashAlgorithm, offset: Int): String =
        engine.totp(secret, period, System.currentTimeMillis() / 1000, digits, algorithm.shared(), offset)
    @JvmStatic fun TOTP_Steam(secret: ByteArray, period: Int, digits: Int, algorithm: HashAlgorithm, offset: Int): String =
        TOTP_SteamAt(secret, period, System.currentTimeMillis() / 1000, digits, algorithm, offset)
    @JvmStatic fun TOTP_SteamAt(secret: ByteArray, period: Int, time: Long, digits: Int, algorithm: HashAlgorithm, offset: Int): String =
        engine.steam(secret, period, time, digits, algorithm.shared(), offset)
    @JvmStatic fun HOTP(secret: ByteArray, counter: Long, digits: Int, algorithm: HashAlgorithm): String =
        engine.hotp(secret, counter, digits, algorithm.shared())
    @JvmStatic fun MOTP(PIN: String, secret: String, epoch: Long, offset: Int): String =
        engine.motp(PIN, secret, epoch, offset)
}
