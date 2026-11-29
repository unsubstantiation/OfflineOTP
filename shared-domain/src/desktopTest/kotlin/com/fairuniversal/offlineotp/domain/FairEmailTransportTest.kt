package com.fairuniversal.offlineotp.domain

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlin.test.*

/** Independent JVM provider exercises common orchestration against fixed external crypto vectors. */
class FairEmailTransportTest {
    private class JcaTransport : FairEmailTransport {
        override fun derive(password: ByteArray, salt: ByteArray, version: Int): ByteArray {
            val chars = password.decodeToString().toCharArray()
            val spec = PBEKeySpec(chars, salt, if (version == 0) 65536 else 120000, 256)
            chars.fill('\u0000')
            return try { SecretKeyFactory.getInstance(if (version == 0) "PBKDF2WithHmacSHA1" else "PBKDF2WithHmacSHA512").generateSecret(spec).encoded }
            finally { spec.clearPassword() }
        }
        override fun decrypt(key: ByteArray, iv: ByteArray, ciphertext: ByteArray, version: Int): ByteArray {
            val cipher = Cipher.getInstance(if (version == 0) "AES/CBC/PKCS5Padding" else "AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), if (version == 0) IvParameterSpec(iv) else GCMParameterSpec(128, iv))
            return cipher.doFinal(ciphertext)
        }
        override fun gunzip(input: ByteArray, limit: Int): ByteArray {
            val out = ByteArrayOutputStream(); val chunk = ByteArray(4096)
            try { GZIPInputStream(ByteArrayInputStream(input)).use { stream ->
                while (true) {
                    val read = stream.read(chunk); if (read < 0) break
                    if (out.size() + read > limit) throw FairEmailTransportFailure("TOO_LARGE")
                    out.write(chunk, 0, read)
                }
            }; return out.toByteArray() } finally { chunk.fill(0); out.reset() }
        }
    }
    @Test fun independentlyGeneratedEncryptedPlainAndGzipVersionsImportTheSameDocument() {
        val importer = FairEmailImport(JcaTransport())
        val expected = importer.importFile(FairEmailVectors.bytes(FairEmailVectors.plain), null, 9007199254740993).json
        assertNotNull(expected)
        for (fixture in listOf(FairEmailVectors.gzip, FairEmailVectors.v0Plain, FairEmailVectors.v0Gzip, FairEmailVectors.v1Plain, FairEmailVectors.v1Gzip)) {
            val result = importer.importFile(FairEmailVectors.bytes(fixture), FairEmailVectors.password, 9007199254740993)
            assertNull(result.error); assertEquals(expected, result.json)
        }
    }
    @Test fun incorrectPasswordsAndTamperedGcmTagsNeverReturnEntries() {
        val importer = FairEmailImport(JcaTransport())
        for (fixture in listOf(FairEmailVectors.v0Plain, FairEmailVectors.v1Gzip)) {
            val result = importer.importFile(FairEmailVectors.bytes(fixture), "wrong", 0)
            assertEquals("DECRYPTION_FAILED", result.error); assertNull(result.json)
        }
        val tampered = FairEmailVectors.bytes(FairEmailVectors.v1Gzip); tampered[tampered.lastIndex] = (tampered.last().toInt() xor 1).toByte()
        assertEquals("DECRYPTION_FAILED", importer.importFile(tampered, FairEmailVectors.password, 0).error)
    }
}
