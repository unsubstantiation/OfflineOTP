package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.*
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Assert.assertArrayEquals
import org.junit.Test
import com.fairuniversal.offlineotp.domain.EntryRecordAlgorithm

class SharedOtpEngineTest {
    private class Crypto : OtpCrypto {
        var returned: ByteArray? = null
        override fun hmac(algorithm: EntryRecordAlgorithm, key: ByteArray, message: ByteArray): ByteArray {
            val name = "Hmac" + algorithm.name
            return Mac.getInstance(name).run { init(SecretKeySpec(key, name)); doFinal(message) }.also { returned = it }
        }
    }
    @Test fun sharedRecordsPreserveUnknownFieldsAndGenerateGoldenCodes() {
        val document = EntryDocumentCodec().decode("""[{"type":"TOTP","label":"test","secret":"JBSWY3DPEHPK3PXP","future":{"enabled":true}}]""").document!!
        try {
            val record = document.entries.single()
            val original = record.json()
            val crypto = Crypto()
            val engine = OtpEngine(crypto)
            assertEquals("324550", engine.code(record, 1700000000))
            assertTrue(crypto.returned!!.all { it == 0.toByte() })
            assertEquals("2KM2P", engine.steam(com.fairuniversal.offlineotp.domain.InterchangeEncoding.unbase32("JBSWY3DPEHPK3PXP"), 30, 1700000000, 5, EntryRecordAlgorithm.SHA1))
            assertEquals(original, record.json())
        } finally { document.destroy() }
    }
    @Test fun legacyMotpMatchesIndependentDigestAcrossPaddingBoundariesAndUnicode() {
        val engine = OtpEngine(Crypto())
        for (length in listOf(0, 1, 42, 43, 44, 45, 55, 56, 63, 64, 127, 128, 2048)) {
            val secret = "s".repeat(length)
            val expected = MessageDigest.getInstance("MD5").digest(("170000000" + secret + "1234").toByteArray())
                .joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }.take(6)
            assertEquals(expected, engine.motp("1234", secret, 1700000000))
        }
        val text = "170000000密钥🔐é"
        val expected = MessageDigest.getInstance("MD5").digest(text.toByteArray())
            .joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }.take(6)
        assertEquals(expected, engine.motp("é", "密钥🔐", 1700000000))
    }
    @Test fun missingPinAndNonOtpRecordsHaveExplicitOutcomes() {
        val document = EntryDocumentCodec().decode("""[{"type":"MOTP","label":"test","secret":"ME======"},{"type":"NOTE","label":"note","secret":"ME======"}]""").document!!
        try {
            val engine = OtpEngine(Crypto())
            assertEquals("PINREQ", engine.code(document.entries[0], 0))
            assertThrows(IllegalArgumentException::class.java) { engine.code(document.entries[1], 0) }
        } finally { document.destroy() }
    }
    @Test fun invalidInputsAndMalformedProviderResultsNeverProduceCodes() {
        val engine = OtpEngine(Crypto())
        assertThrows(IllegalArgumentException::class.java) { engine.hotp(byteArrayOf(1), -1, 6, EntryRecordAlgorithm.SHA1) }
        assertThrows(IllegalArgumentException::class.java) { engine.totp(byteArrayOf(1), 0, 0, 6, EntryRecordAlgorithm.SHA1) }
        assertThrows(IllegalArgumentException::class.java) { engine.steam(byteArrayOf(1), 30, 0, 6, EntryRecordAlgorithm.SHA1) }
        val returned = byteArrayOf(42)
        val broken = OtpEngine(object : OtpCrypto {
            override fun hmac(algorithm: EntryRecordAlgorithm, key: ByteArray, message: ByteArray) = returned
        })
        assertThrows(IllegalStateException::class.java) { broken.hotp(byteArrayOf(1), 0, 6, EntryRecordAlgorithm.SHA1) }
        assertEquals(0.toByte(), returned[0])
    }
    @Test fun portableSequentialArgonMatchesRfcAndJvmParallelPath() {
        val common = PortableArgon2id()
        val rfc = common.derive(ByteArray(32) { 1 }, ByteArray(16) { 2 }, 32, 3, 4, 32, ByteArray(8) { 3 }, ByteArray(12) { 4 })
        assertEquals("0d640df58d78766c08c037a34a8b53c9d01ef0452d75b65eb52520e96b01e659", rfc.joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') })
        val salt = ByteArray(16) { it.toByte() }
        assertArrayEquals(Argon2id.deriveFromPassword("test", salt, 512, 2, 4, 32), common.deriveFromPassword("test", salt, 512, 2, 4, 32))
    }
}
