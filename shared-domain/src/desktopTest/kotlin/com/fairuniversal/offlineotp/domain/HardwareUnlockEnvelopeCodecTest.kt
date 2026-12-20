package com.fairuniversal.offlineotp.domain

import java.nio.file.Files
import java.nio.file.Paths
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/** The one shared envelope format against the independent golden vectors every build reads. */
class HardwareUnlockEnvelopeCodecTest {
    private val codec = HardwareUnlockEnvelopeCodec(VaultCryptoEngine(JcaVaultCrypto()))

    private fun EntryObject.text(key: String) = (this[key] as EntryText).value
    private fun EntryObject.bytes(key: String) = Base64.getDecoder().decode(text(key))

    @Test
    fun goldenVectorsSealByteIdenticallyAndOpenOnlyForTheRightHardwareOutput() {
        val root = EntryJsonText.parse(Files.readString(
            Paths.get("desktop/src/test/resources/golden/hardware-unlock-envelope.json"))) as EntryObject
        for (value in (root["vectors"] as EntryArray).values) {
            val vector = value as EntryObject
            val credentialId = vector.bytes("credentialId")
            val salt = vector.bytes("salt")
            val prf = vector.bytes("prf")
            val vaultKey = vector.bytes("vaultKey")
            val envelope = vector.bytes("envelope")
            assertContentEquals(envelope, codec.seal(credentialId, salt, prf, vaultKey, vector.bytes("nonce")))
            assertContentEquals(vaultKey, codec.open(envelope, prf))
            val request = codec.request(envelope)
            assertContentEquals(credentialId, request!!.credentialId)
            assertContentEquals(salt, request.salt)
            assertEquals("HardwareUnlockRequest(redacted)", request.toString())
            for (offset in envelope.indices) {
                val changed = envelope.copyOf().also { it[offset] = (it[offset].toInt() xor 1).toByte() }
                assertNull(codec.open(changed, prf), "edited byte $offset")
            }
            for (size in 0 until envelope.size) assertNull(codec.open(envelope.copyOf(size), prf))
            assertNull(codec.open(envelope, ByteArray(31) { 0 }))
        }
    }

    @Test
    fun boundsAreRefusedBeforeAnyKeyDerivation() {
        val id = byteArrayOf(1)
        val salt = ByteArray(32) { 2 }
        val prf = ByteArray(32) { 3 }
        val key = ByteArray(32) { 4 }
        assertFailsWith<IllegalArgumentException> { codec.seal(ByteArray(0), salt, prf, key) }
        assertFailsWith<IllegalArgumentException> { codec.seal(ByteArray(1025), salt, prf, key) }
        assertFailsWith<IllegalArgumentException> { codec.seal(id, ByteArray(0), prf, key) }
        assertFailsWith<IllegalArgumentException> { codec.seal(id, salt, prf, ByteArray(15)) }
        assertFailsWith<IllegalArgumentException> { codec.seal(id, salt, prf, key, ByteArray(11)) }
        assertNull(codec.request(ByteArray(3000)))
        assertNull(codec.request(ByteArray(0)))
        // A repeated wrap uses fresh entropy, never the golden nonce.
        val first = codec.seal(id, salt, prf, key)
        val second = codec.seal(id, salt, prf, key)
        assertEquals(false, first.contentEquals(second))
        assertContentEquals(key, codec.open(first, prf))
        assertContentEquals(key, codec.open(second, prf))
    }
}
