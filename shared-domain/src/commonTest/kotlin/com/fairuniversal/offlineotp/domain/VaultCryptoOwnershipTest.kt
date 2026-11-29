package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue

/** These are ownership probes, not substitute cryptographic providers or vector proofs. */
class VaultCryptoOwnershipTest {
    private class Probe : VaultCryptoPrimitives {
        var password: ByteArray? = null
        var output: ByteArray? = null
        var nonce: ByteArray? = null
        var ciphertext: ByteArray? = null
        var fail = false
        var wrongSize = false
        override fun pbkdf2(password: ByteArray, salt: ByteArray, iterations: Int): ByteArray {
            this.password = password
            check(!fail)
            return ByteArray(if (wrongSize) 31 else 32) { it.toByte() }.also { output = it }
        }
        override fun seal(key: ByteArray, nonce: ByteArray, plaintext: ByteArray, aad: ByteArray): ByteArray =
            ByteArray(plaintext.size + 16) { 9 }.also { output = it }
        override fun open(key: ByteArray, nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray {
            this.nonce = nonce; this.ciphertext = ciphertext
            check(!fail)
            return ByteArray(ciphertext.size - 16)
        }
        override fun sha256(input: ByteArray) = ByteArray(if (wrongSize) 31 else 32) { 9 }.also { output = it }
        override fun hmacSha256(key: ByteArray, input: ByteArray) = sha256(input)
        override fun random(count: Int) = ByteArray(if (wrongSize) count - 1 else count) { 9 }.also { output = it }
    }
    @Test fun derivedPasswordBuffersAndSplitMaterialAreClearedOnSuccessAndFailure() {
        val probe = Probe(); val engine = VaultCryptoEngine(probe)
        val salt = ByteArray(16) { 5 }
        val credentials = engine.credentials("synthetic 🔑", salt, 1)
        assertTrue(probe.password!!.all { it == 0.toByte() })
        assertTrue(probe.output!!.all { it == 0.toByte() })
        val key = credentials.keyBytes(); key.fill(0)
        assertEquals(1.toByte(), credentials.keyBytes()[1])
        assertEquals("VaultCredentials(redacted)", credentials.toString())
        credentials.destroy(); credentials.destroy()
        assertFails { credentials.keyBytes() }
        probe.fail = true
        assertFails { engine.pbkdf2("synthetic", salt, 1) }
        assertTrue(probe.password!!.all { it == 0.toByte() })
        assertTrue(salt.all { it == 5.toByte() })
    }
    @Test fun aeadTemporaryOutputsAndSlicedInputsAreClearedOnAllPaths() {
        val probe = Probe(); val engine = VaultCryptoEngine(probe)
        val key = ByteArray(32) { 1 }; val nonce = ByteArray(12) { 2 }; val plain = byteArrayOf(3)
        val sealed = engine.seal(plain, key, nonce, byteArrayOf())
        assertTrue(probe.output!!.all { it == 0.toByte() })
        engine.open(sealed, key, byteArrayOf())
        assertTrue(probe.nonce!!.all { it == 0.toByte() }); assertTrue(probe.ciphertext!!.all { it == 0.toByte() })
        probe.fail = true
        assertFails { engine.open(sealed, key, byteArrayOf()) }
        assertTrue(probe.nonce!!.all { it == 0.toByte() }); assertTrue(probe.ciphertext!!.all { it == 0.toByte() })
        assertTrue(key.all { it == 1.toByte() }); assertTrue(nonce.all { it == 2.toByte() })
        assertContentEquals(byteArrayOf(3), plain)
        assertEquals(29, sealed.size)
    }
    @Test fun malformedPrimitiveResultsAndEntropyFailuresNeverEscapeOrFallBack() {
        val probe = Probe(); val engine = VaultCryptoEngine(probe); probe.wrongSize = true
        assertFails { engine.pbkdf2("synthetic", ByteArray(16), 1) }
        assertTrue(probe.output!!.all { it == 0.toByte() })
        assertTrue(probe.password!!.all { it == 0.toByte() })
        assertFails { engine.sha256(byteArrayOf()) }; assertTrue(probe.output!!.all { it == 0.toByte() })
        assertFails { engine.hmacSha256(byteArrayOf(1), byteArrayOf()) }; assertTrue(probe.output!!.all { it == 0.toByte() })
        assertFails { engine.random(12) }; assertTrue(probe.output!!.all { it == 0.toByte() })
        assertFails { engine.sealRandom(byteArrayOf(1), ByteArray(32)) }
        assertEquals("VaultCryptoEngine(redacted)", engine.toString())
    }
}
