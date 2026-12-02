package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class VaultContainerCryptoTest {
    private class Primitives : VaultCryptoPrimitives {
        var randomCalls = 0; var sealCalls = 0; var openCalls = 0
        var failSeal = false
        var nonce = byteArrayOf(); var aad = byteArrayOf(); var encrypted = byteArrayOf()
        override fun random(count: Int): ByteArray { randomCalls++; return ByteArray(count) { 7 }.also { nonce = it } }
        override fun seal(key: ByteArray, nonce: ByteArray, plaintext: ByteArray, aad: ByteArray): ByteArray {
            sealCalls++; assertTrue(aad.size == 40); this.aad = aad
            if (failSeal) error("crypto unavailable")
            return (plaintext + ByteArray(16) { 8 }).also { encrypted = it }
        }
        override fun open(key: ByteArray, nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray {
            openCalls++; this.aad = aad
            return ciphertext.copyOfRange(0, ciphertext.size - 16)
        }
        override fun pbkdf2(password: ByteArray, salt: ByteArray, iterations: Int): ByteArray = error("Unused")
        override fun sha256(input: ByteArray): ByteArray = error("Unused")
        override fun hmacSha256(key: ByteArray, input: ByteArray): ByteArray = error("Unused")
    }
    private fun header(kdf: String = "argon2id") = assertNotNull(VaultProtocol().makeVaultHeader(kdf, ByteArray(16), 32, 1, 1).header).bytes()
    @Test fun exactFramingRoundTripAndCleanupPreserveBorrowedInputs() {
        val primitives = Primitives(); val owner = VaultContainerCrypto(VaultCryptoEngine(primitives))
        val descriptor = header(); val before = descriptor.copyOf(); val key = ByteArray(32) { 2 }; val plaintext = byteArrayOf(1, 2, 3)
        val sealed = owner.seal(plaintext, key, descriptor)
        assertNull(sealed.failure)
        val bytes = assertNotNull(sealed.bytes())
        assertContentEquals(descriptor + ByteArray(12) { 7 } + plaintext + ByteArray(16) { 8 }, bytes)
        assertTrue(primitives.nonce.all { it == 0.toByte() }); assertTrue(primitives.aad.all { it == 0.toByte() })
        assertTrue(primitives.encrypted.all { it == 0.toByte() })
        sealed.destroy(); sealed.destroy(); assertNull(sealed.bytes())
        val opened = owner.open(bytes, key)
        assertNull(opened.failure); assertContentEquals(plaintext, opened.bytes())
        val copy = assertNotNull(opened.bytes()); copy.fill(0); assertContentEquals(plaintext, opened.bytes())
        opened.destroy(); assertNull(opened.bytes())
        assertContentEquals(before, descriptor); assertContentEquals(byteArrayOf(1, 2, 3), plaintext)
        assertTrue(key.all { it == 2.toByte() }); assertEquals(1, primitives.randomCalls)
    }
    @Test fun invalidSealInputsNeverReachEntropyOrCrypto() {
        val primitives = Primitives(); val owner = VaultContainerCrypto(VaultCryptoEngine(primitives))
        val cases = listOf(Triple(byteArrayOf(), ByteArray(32), header()),
            Triple(byteArrayOf(1), ByteArray(16), header()), Triple(byteArrayOf(1), ByteArray(32), header().copyOf(39)),
            Triple(ByteArray(VaultProtocol.MAX_PLAINTEXT_BYTES + 1), ByteArray(32), header()))
        for ((plaintext, key, descriptor) in cases) {
            val result = owner.seal(plaintext, key, descriptor)
            assertEquals(VaultContainerCryptoFailure.INPUT, result.failure); assertNull(result.bytes())
        }
        assertEquals(0, primitives.randomCalls); assertEquals(0, primitives.sealCalls)
    }
    @Test fun invalidContainerAndKeyAreDistinctAndCryptoFailureClearsTemporaries() {
        val primitives = Primitives(); val owner = VaultContainerCrypto(VaultCryptoEngine(primitives))
        assertEquals(VaultContainerCryptoFailure.FORMAT, owner.open(ByteArray(68), ByteArray(32)).failure)
        assertEquals(VaultContainerCryptoFailure.KEY, owner.open(header() + ByteArray(29), ByteArray(16)).failure)
        assertEquals(0, primitives.openCalls)
        primitives.failSeal = true
        val failed = owner.seal(byteArrayOf(1), ByteArray(32), header())
        assertEquals(VaultContainerCryptoFailure.CRYPTO, failed.failure); assertNull(failed.bytes())
        assertTrue(primitives.nonce.all { it == 0.toByte() }); assertTrue(primitives.aad.all { it == 0.toByte() })
    }
}
