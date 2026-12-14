package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class SshBossBackupReaderTest {
    private class Probe(private val fail: Boolean = false) : SshBossBackupCrypto {
        var calls = 0
        val owned = mutableListOf<ByteArray>()
        val borrowed = mutableListOf<ByteArray>()
        override fun derive(password: String, salt: ByteArray): ByteArray {
            calls++; borrowed.add(salt)
            return ByteArray(32) { 7 }.also { owned.add(it) }
        }
        override fun open(key: ByteArray, nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray {
            borrowed.add(nonce); borrowed.add(ciphertext); borrowed.add(aad)
            assertContentEquals("sshboss-26-11-20-00".encodeToByteArray(), aad.copyOfRange(0, 19))
            assertEquals(47, aad.size)
            if (fail) throw IllegalArgumentException("private provider detail")
            return SshBossBackupVectors.document.encodeToByteArray().also { owned.add(it) }
        }
    }
    @Test fun ownershipAndCategoryProjectionAreSharedAndExcludedCategoriesNeverEscape() {
        for (fail in listOf(false, true)) {
            val probe = Probe(fail)
            val wire = InterchangeEncoding.unbase64(SshBossBackupVectors.encrypted)
            val before = wire.copyOf()
            val result = SshBossBackupReader(probe).open(wire, SshBossBackupVectors.password)
            assertEquals(if (fail) "AUTHENTICATION" else null, result.error)
            assertContentEquals(before, wire)
            for (bytes in probe.owned + probe.borrowed) assertTrue(bytes.all { it == 0.toByte() })
            if (!fail) {
                val json = assertNotNull(result.json)
                val parsed = assertNotNull(EntryDocumentCodec().decode(json).document)
                try {
                    assertEquals(listOf(EntryRecordKind.SSH_KEY, EntryRecordKind.PASSWORD), parsed.entries.map { it.parameters.kind })
                    val encoded = (EntryJsonText.parse(json) as EntryArray).values.last() as EntryObject
                    val raw = InterchangeEncoding.unbase32((encoded["secret"] as EntryText).value)
                    val fields = try { assertNotNull(CredentialMaterialCodec().passwordDecode(raw)) } finally { raw.fill(0) }
                    val all = fields.values.joinToString("|")
                    for (secret in listOf("login-secret", "proxy-secret", "jump-secret", "private-key-passphrase", "jump-key-passphrase"))
                        assertTrue(all.contains(secret))
                    assertFalse(all.contains("DO-NOT-IMPORT")); assertFalse(all.contains("IGNORED-"))
                    assertFalse(json.contains("DO-NOT-IMPORT"))
                    assertTrue(SshBossInterchangeCodec.KEY_LABEL in fields.names)
                    assertTrue(SshBossInterchangeCodec.TUNNEL_LABEL in fields.names)
                } finally { parsed.destroy() }
            }
        }
    }
    @Test fun noLegacyFallbackAndInvalidFramingNeverReachesKdf() {
        val probe = Probe(); val reader = SshBossBackupReader(probe)
        for (wire in listOf("SSHBVLT2".encodeToByteArray(), "[site]\npassword=secret".encodeToByteArray(),
            "{\"version\":1,\"sessions_ini\":\"x\"}".encodeToByteArray(), "[]".encodeToByteArray(),
            InterchangeEncoding.unbase64(SshBossBackupVectors.encrypted).copyOf(62))) {
            assertEquals("INVALID_FORMAT", reader.open(wire, "password").error)
        }
        assertEquals(0, probe.calls)
        val wire = InterchangeEncoding.unbase64(SshBossBackupVectors.encrypted)
        assertEquals("INVALID_PASSWORD", reader.open(wire, null).error)
        assertEquals("INVALID_PASSWORD", reader.open(wire, "bad\uD800").error)
        assertEquals(0, probe.calls)
    }
    @Test fun malformedSelectedCategoriesReferencesAndDuplicatesRejectAtomically() {
        val document = SshBossBackupVectors.document
        for (bad in listOf(document.replace("\"schema\":1", "\"schema\":2"),
            document.replace("\"schema\":1", "\"schema\":1,\"schema\":1"),
            document.replace("vaultkey://0123456789abcdef0123456789abcdef", "vaultkey://ffffffffffffffffffffffffffffffff"),
            document.replace("\"password_raw\":null", "\"password_raw\":\"unreadable\""),
            document.replace("\"private_b64\":", "\"private_b64\":false,\"duplicate\":"))) {
            assertFails { SshBossCategoryDocument().decode(bad) }
        }
        assertFails { SshBossCategoryDocument().decode("{\"schema\":1,\"categories\":{\"preferences\":{}}}") }
        assertFails { SshBossCategoryDocument().decode("{\"schema\":1,\"categories\":{\"ssh_keys\":null}}") }
    }
}
