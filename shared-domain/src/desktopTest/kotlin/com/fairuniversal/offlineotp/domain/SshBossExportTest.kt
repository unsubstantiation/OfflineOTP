package com.fairuniversal.offlineotp.domain

import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.test.*

class SshBossExportTest {
    private class JcaCrypto : SshBossExportCrypto, SshBossBackupCrypto {
        val returned = mutableListOf<ByteArray>()
        // The KDF itself is pinned separately below. The export test uses the
        // independent fixed key rather than repeat 64 MiB of Argon2 work.
        override fun derive(password: String, salt: ByteArray): ByteArray =
            (if (password == "export-password") SshBossVectors.bytes(SshBossVectors.derived) else ByteArray(32)).also { returned.add(it) }
        override fun open(key: ByteArray, nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray = cipher(Cipher.DECRYPT_MODE, key, nonce, ciphertext, aad).also { returned.add(it) }
        override fun seal(key: ByteArray, nonce: ByteArray, plaintext: ByteArray, aad: ByteArray): ByteArray = cipher(Cipher.ENCRYPT_MODE, key, nonce, plaintext, aad).also { returned.add(it) }
        private fun cipher(mode: Int, key: ByteArray, nonce: ByteArray, bytes: ByteArray, aad: ByteArray): ByteArray {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce)); cipher.updateAAD(aad)
            return cipher.doFinal(bytes)
        }
        fun assertWiped() = returned.forEach { assertTrue(it.all { b -> b == 0.toByte() }) }
    }
    @Test fun portableArgon2MatchesIndependent64MiBThreePassOneLaneKey() {
        val salt = ByteArray(16) { it.toByte() }
        val derived = PortableArgon2id().deriveFromPassword("export-password", salt, 65536, 3, 1, 32)
        try { assertContentEquals(SshBossVectors.bytes(SshBossVectors.derived), derived) }
        finally { derived.fill(0); salt.fill(0) }
    }
    @Test fun exportMatchesTheIndependentEnvelopeAndWipesProviderBuffers() {
        val crypto = JcaCrypto(); val export = SshBossExport(crypto)
        val document = SshBossInterchangeCodec().importDocument(SshBossVectors.bytes(SshBossVectors.plain).decodeToString())
        assertTrue(document.contains("9007199254740993"))
        val salt = ByteArray(16) { it.toByte() }; val nonce = ByteArray(12) { (it + 16).toByte() }
        val sealed = export.exportFile(document, "export-password", salt, nonce)
        try {
            assertNull(sealed.error)
            assertContentEquals(SshBossVectors.bytes(SshBossVectors.encrypted), sealed.bytes)
            crypto.assertWiped()
        } finally { sealed.destroy() }
        assertTrue(sealed.bytes!!.all { it == 0.toByte() })
        assertEquals("INVALID_PASSWORD", export.exportFile(document, "", salt, nonce).error)
        assertEquals("INVALID_FORMAT", export.exportFile("[]", "export-password", salt, nonce).error)
        assertEquals("INVALID_FORMAT", export.exportFile(document, "export-password", salt.copyOf(15), nonce).error)
        assertContentEquals(ByteArray(16) { it.toByte() }, salt); assertContentEquals(ByteArray(12) { (it + 16).toByte() }, nonce)
    }
    @Test fun currentBackupIndependentArgonAndAesGcmVectorAuthenticatesFullHeader() {
        val primitive = JcaCrypto()
        val reader = SshBossBackupReader(object : SshBossBackupCrypto {
            override fun derive(password: String, salt: ByteArray): ByteArray =
                PortableArgon2id().deriveFromPassword(password, salt, 65536, 3, 1, 32)
            override fun open(key: ByteArray, nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray =
                primitive.open(key, nonce, ciphertext, aad)
        })
        val wire = InterchangeEncoding.unbase64(SshBossBackupVectors.encrypted)
        val result = reader.open(wire, SshBossBackupVectors.password)
        assertNull(result.error)
        assertEquals(SshBossCategoryDocument().decode(SshBossBackupVectors.document), result.json)
        primitive.assertWiped()
        for (offset in listOf(8, 19, 35, 47, wire.lastIndex)) {
            val changed = wire.copyOf(); changed[offset] = (changed[offset].toInt() xor 1).toByte()
            assertEquals("AUTHENTICATION", reader.open(changed, SshBossBackupVectors.password).error)
        }
    }
}
