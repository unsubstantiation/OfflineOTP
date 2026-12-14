package com.fairuniversal.offlineotp.domain

import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.test.*

class SshBossTransportTest {
    private class JcaCrypto : SshBossCrypto {
        val returned = mutableListOf<ByteArray>()
        // The KDF itself is pinned separately below. Other transport tests use the independent
        // fixed key to avoid repeatedly doing 64 MiB Argon2 work for each authentication refusal.
        override fun derive(password: String, salt: ByteArray): ByteArray =
            (if (password == "export-password") SshBossVectors.bytes(SshBossVectors.derived) else ByteArray(32)).also { returned.add(it) }
        override fun open(key: ByteArray, nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray = cipher(Cipher.DECRYPT_MODE, key, nonce, ciphertext, aad).also { returned.add(it) }
        override fun seal(key: ByteArray, nonce: ByteArray, plaintext: ByteArray, aad: ByteArray): ByteArray = cipher(Cipher.ENCRYPT_MODE, key, nonce, plaintext, aad).also { returned.add(it) }
        private fun cipher(mode: Int, key: ByteArray, nonce: ByteArray, bytes: ByteArray, aad: ByteArray): ByteArray {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce)); cipher.updateAAD(aad)
            return cipher.doFinal(bytes)
        }
        override fun hmac(key: ByteArray, data: ByteArray): ByteArray {
            val mac = Mac.getInstance("HmacSHA256"); mac.init(SecretKeySpec(key, "HmacSHA256"))
            return mac.doFinal(data).also { returned.add(it) }
        }
        fun assertWiped() = returned.forEach { assertTrue(it.all { b -> b == 0.toByte() }) }
    }
    @Test fun portableArgon2MatchesIndependent64MiBThreePassOneLaneKey() {
        val salt = ByteArray(16) { it.toByte() }
        val derived = PortableArgon2id().deriveFromPassword("export-password", salt, 65536, 3, 1, 32)
        try { assertContentEquals(SshBossVectors.bytes(SshBossVectors.derived), derived) }
        finally { derived.fill(0); salt.fill(0) }
    }
    @Test fun rustSshBoss1VectorAuthenticatesBeforeReleaseAndClearsDerivedKeysAndStreams() {
        val crypto = JcaCrypto(); val transport = SshBossTransport(crypto)
        val master = ByteArray(32) { it.toByte() }; val copy = master.copyOf()
        assertEquals("S3cr3t!Pass#2026", transport.decryptToken(SshBossVectors.token, master))
        crypto.assertWiped(); assertContentEquals(copy, master)
        val bad = SshBossVectors.token.dropLast(4) + "AAAA"
        assertFails { transport.decryptToken(bad, master) }; crypto.assertWiped()
        val encrypted = "[Prod]\npassword=${SshBossVectors.token}\nproxy_password=${SshBossVectors.token}\ntunnel_password=${SshBossVectors.token}\n"
        val b64 = kotlin.io.encoding.Base64.Default.encode(master)
        val bundle = EntryObject(mapOf("version" to EntryNumber("1"), "sessions_ini" to EntryText(encrypted), "sessions_key_b64" to EntryText(b64))).json()
        assertFalse(SshBossInterchangeCodec().needsMasterKey(bundle.encodeToByteArray()))
        val imported = transport.importFile(bundle.encodeToByteArray(), null, null)
        assertNull(imported.error); assertNotNull(imported.json); crypto.assertWiped(); assertContentEquals(copy, master)
        assertEquals("MISSING_MASTER_KEY", transport.importFile(encrypted.encodeToByteArray(), null, null).error)
    }
    @Test fun independentEncryptedVaultRoundTripsAndAuthenticationFailuresAreAtomic() {
        val crypto = JcaCrypto(); val transport = SshBossTransport(crypto)
        val wire = SshBossVectors.bytes(SshBossVectors.encrypted); val original = wire.copyOf()
        val imported = transport.importFile(wire, "export-password", null)
        assertNull(imported.error); assertNotNull(imported.json); assertTrue(imported.json.contains("9007199254740993"))
        crypto.assertWiped(); assertContentEquals(original, wire)
        val salt = ByteArray(16) { it.toByte() }; val nonce = ByteArray(12) { (it + 16).toByte() }
        val sealed = transport.exportFile(imported.json, "export-password", salt, nonce)
        try {
            assertNull(sealed.error); assertContentEquals(wire, sealed.bytes)
            crypto.assertWiped()
            assertEquals(imported.json, transport.importFile(sealed.bytes!!, "export-password", null).json)
        } finally { sealed.destroy() }
        assertTrue(sealed.bytes.all { it == 0.toByte() })
        assertEquals("AUTHENTICATION", transport.importFile(wire, "wrong", null).error)
        for (offset in listOf(24, wire.lastIndex)) {
            val tampered = wire.copyOf(); tampered[offset] = (tampered[offset].toInt() xor 1).toByte()
            val result = transport.importFile(tampered, "export-password", null)
            assertEquals("AUTHENTICATION", result.error); assertNull(result.json)
        }
        assertEquals("INVALID_FORMAT", transport.importFile(wire.copyOf(40), "export-password", null).error)
        assertEquals("INVALID_PASSWORD", transport.exportFile(imported.json, "", salt, nonce).error)
        assertContentEquals(ByteArray(16) { it.toByte() }, salt); assertContentEquals(ByteArray(12) { (it + 16).toByte() }, nonce)
        crypto.assertWiped()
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
