/*
 * Copyright (c) 2026 unsubstantiation (fairuniversal.com)
 *
 * On-device vectors for the app's core crypto and database surfaces. The host suite exercises the
 * same GCMParameterSpec crypto path, while the real database transaction requires an Android
 * runtime. The calculator/document vectors are repeated here so a device failure points at
 * platform integration, not the algorithm.
 *
 * The suite is wired in app/build.gradle (androidx.test ext:junit/runner/core) and runs on
 * a connected device or emulator.
 */
package com.fairuniversal.offlineotp

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.DatabaseHelper
import com.fairuniversal.offlineotp.Utilities.RfcTestVectors
import com.fairuniversal.offlineotp.Utilities.CryptoPrimitives
import com.fairuniversal.offlineotp.Utilities.TokenCalculator
import com.fairuniversal.offlineotp.Utilities.VaultReadResult
import com.fairuniversal.offlineotp.Utilities.VaultWriteResult
import javax.crypto.AEADBadTagException
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

@RunWith(AndroidJUnit4::class)
class ApplicationTest {
    @Test
    fun rfc6238TotpVectors() {
        for ((timestamp, expected) in RfcTestVectors.totpSha1) {
            assertEquals(expected, TokenCalculator.TOTP_RFC6238(RfcTestVectors.secret, 30, timestamp, 8, TokenCalculator.HashAlgorithm.SHA1))
        }
    }

    @Test
    fun rfc4226HotpVectors() {
        for ((counter, token) in RfcTestVectors.hotpSha1.withIndex()) {
            assertEquals(token, TokenCalculator.HOTP(RfcTestVectors.secret, counter.toLong(), 6, TokenCalculator.HashAlgorithm.SHA1))
        }
    }

    /**
     * The stored document format, byte-exact: field names, their order, the conditional
     * period/counter/pin fields and the re-encoded Base32 seed. An ordering or naming change
     * in EntryRecordWriter fails here (and in EntryRecordWriterTest and StoredEntryTest).
     */
    @Test
    fun testEntry() {
        val entry = Entry(Entry.OTPType.TOTP, "JBSWY3DPEHPK3PXP", 30, 6, "Example", "alice",
            TokenCalculator.HashAlgorithm.SHA1)
        assertEquals("""{"secret":"JBSWY3DPEHPK3PXP","issuer":"Example","label":"alice",""" +
            """"digits":6,"type":"TOTP","algorithm":"SHA1","thumbnail":"Default",""" +
            """"last_used":0,"used_frequency":0,"period":30}""",
            entry.toJSON().toString())
    }

    @Test
    fun entryParsingAndSerializationRoundTrip() {
        val original = Entry(Entry.OTPType.HOTP, "JBSWY3DPEHPK3PXP", 7L, 6, "Example", "alice",
            TokenCalculator.HashAlgorithm.SHA1)
        val restored = Entry(original.toJSON())
        assertEquals(original, restored)
        assertEquals("JBSWY3DPEHPK3PXP", restored.getSecretEncoded())

        // Failures are IllegalArgumentException carrying only the error name, never the input.
        for (invalid in listOf(
            JSONObject("""{"secret":""}"""),
            JSONObject("""{"secret":"JBSWY3DPEHPK3PXP","label":"l","type":"hotp"}"""),
            "otpauth://totp/alice",
            "otpauth://hotp/alice?secret=JBSWY3DPEHPK3PXP"
        )) {
            try {
                if (invalid is JSONObject) Entry(invalid) else Entry(invalid as String)
                throw AssertionError("invalid input accepted")
            } catch (expected: IllegalArgumentException) {
                // expected
            }
        }
    }

    /**
     * A full vault round trip through the real transaction path. The test wipes the vault
     * afterwards; it is skipped when a vault already exists so it never destroys real data.
     */
    @Test
    fun databaseRoundTrip() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue("a vault already exists; refusing to touch it",
            DatabaseHelper.canInitialize(context))

        try {
            val key = DeviceTestSupport.createEmptyVault(context, "a strong test passphrase")
            val first = Entry(Entry.OTPType.TOTP, "JBSWY3DPEHPK3PXP", 30, 6, "Example", "alice",
                TokenCalculator.HashAlgorithm.SHA1)
            val second = Entry(Entry.OTPType.HOTP, "JBSWY3DPEHPK3PXP", 7L, 6, "Example", "bob",
                TokenCalculator.HashAlgorithm.SHA1)
            val expected = listOf(first.toJSON().toString(), second.toJSON().toString())
            assertEquals(VaultWriteResult.Saved, DatabaseHelper.saveVault(context, arrayListOf(first, second), key))

            (DatabaseHelper.readVault(context, key) as VaultReadResult.Loaded).use { loaded ->
                val entries = loaded.takeEntries()
                try { assertEquals(expected, entries.map { it.toJSON().toString() }) }
                finally { entries.forEach { it.destroy() } }
            }

            val wrongKey = SecretKeySpec(CryptoPrimitives.generateRandom(32), "AES")
            assertTrue("a wrong key decrypted the vault",
                DatabaseHelper.readVault(context, wrongKey) is VaultReadResult.Unavailable)
        } finally {
            DatabaseHelper.wipeDatabase(context)
        }
    }

    @Test
    fun aesGcmRoundTripWithTheAndroidProviders() {
        val key: SecretKey = SecretKeySpec(CryptoPrimitives.generateRandom(32), "AES")
        val plaintext = CryptoPrimitives.generateRandom(123)
        val ciphertext = CryptoPrimitives.encrypt(key, plaintext)
        assertArrayEquals(plaintext, CryptoPrimitives.decrypt(key, ciphertext))
        assertFalse(plaintext.contentEquals(ciphertext))

        // The nonce-prefixed framing: 12-byte nonce + ciphertext + 16-byte tag.
        assertEquals(Constants.ENCRYPTION_IV_LENGTH + plaintext.size + 16, ciphertext.size)
    }

    @Test
    fun aesGcmRejectsTamperedAndTruncatedFrames() {
        val key: SecretKey = SecretKeySpec(CryptoPrimitives.generateRandom(32), "AES")
        val ciphertext = CryptoPrimitives.encrypt(key, ByteArray(64))

        for (position in intArrayOf(0, ciphertext.size / 2, ciphertext.size - 1)) {
            val tampered = ciphertext.copyOf()
            tampered[position] = (tampered[position].toInt() xor 0x01).toByte()
            try {
                CryptoPrimitives.decrypt(key, tampered)
                throw AssertionError("tampered frame accepted at byte $position")
            } catch (expected: AEADBadTagException) {
                // expected
            }
        }

        for (cut in intArrayOf(0, 15, 27)) {
            try {
                CryptoPrimitives.decrypt(key, ciphertext.copyOf(cut))
                throw AssertionError("truncated frame accepted at $cut bytes")
            } catch (expected: IllegalArgumentException) {
                // expected: framing is rejected before any provider work
            }
        }
    }
}
