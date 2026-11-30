package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails

/** Must execute on Apple CI; host JVM vectors do not prove provider linkage or native behavior. */
class AppleVaultCryptoTest {
    @Test fun currentBackupWriterMatchesIndependentVector() { BackupWriterVector.verify(VaultCryptoEngine(AppleVaultCryptoPrimitives())) }
    private fun hex(text: String) = text.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    @Test fun maintainedProviderMatchesNistGcmAndRejectsTampering() {
        val engine = IosVaultCrypto(); val key = ByteArray(16); val nonce = ByteArray(12)
        val sealed = engine.seal(ByteArray(16), key, nonce, byteArrayOf())
        assertContentEquals(nonce + hex("0388dace60b6a392f328c2b971b2fe78ab6e47d42cec13bdf53a67b21257bddf"), sealed)
        assertContentEquals(ByteArray(16), engine.open(sealed, key, byteArrayOf()))
        sealed[sealed.lastIndex] = (sealed.last().toInt() xor 1).toByte()
        assertFails { engine.open(sealed, key, byteArrayOf()) }
        assertContentEquals(byteArrayOf(), engine.open(engine.seal(byteArrayOf(), key, nonce, byteArrayOf()), key, byteArrayOf()))
    }
    @Test fun legacyCredentialSplitHashMacAndEntropyUseAppleProvider() {
        val engine = IosVaultCrypto()
        val credentials = engine.credentials("golden-interop-password", ByteArray(16) { it.toByte() }, 4096)
        try { assertContentEquals(hex("4c953d255781744685145617d0a5b85c"), credentials.verifierBytes()) }
        finally { credentials.destroy() }
        assertContentEquals(hex("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"), engine.sha256("abc".encodeToByteArray()))
        assertContentEquals(hex("b0344c61d8db38535ca8afceaf0bf12b881dc200c9833da726e9376c2e32cff7"), engine.hmacSha256(ByteArray(20) { 11 }, "Hi There".encodeToByteArray()))
        assertEquals(32, engine.hmacSha256(byteArrayOf(1), byteArrayOf()).size)
        assertEquals(32, engine.random(32).size)
    }
}
