package com.fairuniversal.offlineotp.domain

import java.nio.file.Files
import java.nio.file.Paths
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.test.Test
import kotlin.test.assertEquals

class OtpCryptoCorpusTest {
    private val engine = OtpEngine(object : OtpCrypto {
        override fun hmac(algorithm: EntryRecordAlgorithm, key: ByteArray, message: ByteArray): ByteArray =
            Mac.getInstance("Hmac${algorithm.name}").run { init(SecretKeySpec(key, "Hmac${algorithm.name}")); doFinal(message) }
    })
    private fun EntryObject.text(key: String) = (this[key] as EntryText).value
    private fun EntryObject.number(key: String) = (this[key] as EntryNumber).decimal.toLong()
    @Test fun independentTokenVectorsCoverHotpTotpSteamAndLegacyMotp() {
        val root = EntryJsonText.parse(Files.readString(Paths.get("ios/Tests/OfflineOTPKitTests/Fixtures/token-vectors.json"))) as EntryObject
        for (name in listOf("hotp", "totp", "motp")) {
            val group = root[name] as EntryObject
            for (value in (group["vectors"] as EntryArray).values) {
                val vector = value as EntryObject
                if (name == "motp") {
                    assertEquals(vector.text("code"), engine.motp(group.text("pin"), group.text("secret"), vector.number("unixTime"), vector.number("offset").toInt()))
                } else {
                    val bytes = InterchangeEncoding.unbase32(group.text("secretBase32"))
                    try {
                        val algorithm = EntryRecordAlgorithm.valueOf(group.text("algorithm"))
                        val digits = group.number("digits").toInt()
                        if (name == "hotp") assertEquals(vector.text("code"), engine.hotp(bytes, vector.number("counter"), digits, algorithm))
                        else {
                            assertEquals(vector.text("code"), engine.totp(bytes, group.number("period").toInt(), vector.number("unixTime"), digits, algorithm))
                            assertEquals(vector.text("steam"), engine.steam(bytes, group.number("period").toInt(), vector.number("unixTime"), 5, algorithm))
                        }
                    } finally { bytes.fill(0) }
                }
            }
        }
    }
    @Test fun rfc4226AndRfc6238PublishedVectorsStayInKotlin() {
        val seed = "12345678901234567890".encodeToByteArray()
        val hotp = listOf("755224", "287082", "359152", "969429", "338314", "254676", "287922", "162583", "399871", "520489")
        for ((counter, expected) in hotp.withIndex()) assertEquals(expected, engine.hotp(seed, counter.toLong(), 6, EntryRecordAlgorithm.SHA1))
        assertEquals("94287082", engine.totp(seed, 30, 59, 8, EntryRecordAlgorithm.SHA1))
        assertEquals("46119246", engine.totp("12345678901234567890123456789012".encodeToByteArray(), 30, 59, 8, EntryRecordAlgorithm.SHA256))
        assertEquals("90693936", engine.totp("1234567890123456789012345678901234567890123456789012345678901234".encodeToByteArray(), 30, 59, 8, EntryRecordAlgorithm.SHA512))
        seed.fill(0)
    }
}
