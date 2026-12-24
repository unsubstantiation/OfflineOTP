/*
 * Copyright (c) 2026 unsubstantiation (fairuniversal.com)
 *
 * Published vectors for the JVM primitives: AES-GCM, and PBKDF2 for andOTP password backups.
 */
package com.fairuniversal.offlineotp.Utilities

import javax.crypto.AEADBadTagException
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class CryptoPrimitivesTest {

    private fun hex(bytes: ByteArray): String =
        bytes.joinToString("") { String.format("%02x", it) }

    private fun ascii(value: String): ByteArray = value.toByteArray(Charsets.US_ASCII)

    @Test
    fun pbkdf2MatchesRfc6070() {
        // RFC 6070, PBKDF2-HMAC-SHA1, c = 4096, 200-bit vector; the key is 256 bits, so the
        // published vector covers its 25-byte prefix.
        val derived = CryptoPrimitives.generateSymmetricKeyPBKDF2("passwordPASSWORDpassword", 4096,
            ascii("saltSALTsaltSALTsaltSALTsaltSALTsalt")).encoded
        assertEquals(32, derived.size)
        assertEquals("3d2eec4fe41c849b80c8d83662c0e44a8b291a964cf2f07038", hex(derived.copyOfRange(0, 25)))
    }

    @Test
    fun aesGcmMatchesTheNistVector() {
        // NIST GCM test case 2: zero key, zero nonce, one zero block; the frame is ciphertext then tag.
        val key = SecretKeySpec(ByteArray(16), "AES")
        val nonce = IvParameterSpec(ByteArray(12))
        val sealed = CryptoPrimitives.encrypt(key, nonce, ByteArray(16))
        assertEquals("0388dace60b6a392f328c2b971b2fe78ab6e47d42cec13bdf53a67b21257bddf", hex(sealed))
        assertArrayEquals(ByteArray(16), CryptoPrimitives.decrypt(key, nonce, sealed))
        for (index in sealed.indices) {
            val tampered = sealed.copyOf().also { it[index] = (it[index].toInt() xor 1).toByte() }
            try {
                CryptoPrimitives.decrypt(key, nonce, tampered)
                throw AssertionError("tampered byte $index accepted")
            } catch (expected: AEADBadTagException) {
                // required
            }
        }
    }

    @Test
    fun invalidParametersAreRejectedBeforeTheProvider() {
        val salt = ByteArray(8) { 1 }
        val tooLong = "x".repeat(InputPolicy.MAX_TEXT_CHARS + 1)
        for (invalid in listOf<() -> Unit>(
            { CryptoPrimitives.generateSymmetricKeyPBKDF2(null, 1000, salt) },
            { CryptoPrimitives.generateSymmetricKeyPBKDF2("password", 1000, null) },
            { CryptoPrimitives.generateSymmetricKeyPBKDF2("password", 1000, ByteArray(7)) },
            { CryptoPrimitives.generateSymmetricKeyPBKDF2("password", 0, salt) },
            { CryptoPrimitives.generateSymmetricKeyPBKDF2("password",
                com.fairuniversal.offlineotp.domain.KdfPolicy.MAX_BACKUP_PBKDF2 + 1, salt) },
            { CryptoPrimitives.generateSymmetricKeyPBKDF2(tooLong, 1000, salt) }
        )) {
            try {
                invalid()
                throw AssertionError("invalid key parameters accepted")
            } catch (expected: IllegalArgumentException) {
                // required
            }
        }

        // The boundaries themselves remain accepted.
        assertEquals(32, CryptoPrimitives.generateSymmetricKeyPBKDF2(
            "y".repeat(InputPolicy.MAX_TEXT_CHARS), 1, salt).encoded.size)
    }
}
