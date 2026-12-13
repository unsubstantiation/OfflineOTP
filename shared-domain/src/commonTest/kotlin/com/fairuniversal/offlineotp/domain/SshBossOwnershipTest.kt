package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class SshBossOwnershipTest {
    private class Probe : SshBossCrypto {
        val borrowed = mutableListOf<ByteArray>()
        val returned = mutableListOf<ByteArray>()
        var failOpen = false
        var failSeal = false
        override fun derive(password: String, salt: ByteArray): ByteArray {
            borrowed.add(salt)
            return ByteArray(32) { 7 }.also { returned.add(it) }
        }
        override fun open(key: ByteArray, nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray {
            borrowed.add(nonce); borrowed.add(ciphertext)
            if (failOpen) throw IllegalArgumentException("SECRET")
            return SshBossVectors.bytes(SshBossVectors.plain).also { returned.add(it) }
        }
        override fun seal(key: ByteArray, nonce: ByteArray, plaintext: ByteArray, aad: ByteArray): ByteArray {
            borrowed.add(plaintext)
            if (failSeal) throw IllegalArgumentException("SECRET")
            return ByteArray(plaintext.size + 16) { 7 }.also { returned.add(it) }
        }
        override fun hmac(key: ByteArray, data: ByteArray): ByteArray = ByteArray(32).also { returned.add(it) }
        fun assertWiped() { returned.forEach { assertTrue(it.all { b -> b == 0.toByte() }) } }
    }
    @Test fun importDisposesProviderBuffersAndPrivateCopiesButNotTheBorrowedWire() {
        for (fail in listOf(false, true)) {
            val probe = Probe(); probe.failOpen = fail
            val input = SshBossVectors.bytes(SshBossVectors.encrypted); val prior = input.copyOf()
            val result = SshBossTransport(probe).importFile(input, "password", null)
            assertEquals(if (fail) "AUTHENTICATION" else null, result.error)
            probe.assertWiped(); probe.borrowed.forEach { assertTrue(it.all { b -> b == 0.toByte() }) }
            assertContentEquals(prior, input)
        }
    }
    @Test fun exportDisposesPlaintextKeysAndProviderCipherCopiesButBorrowsNonceAndSalt() {
        for (fail in listOf(false, true)) {
            val probe = Probe(); probe.failSeal = fail
            val salt = ByteArray(16) { 1 }; val nonce = ByteArray(12) { 2 }
            val result = SshBossTransport(probe).exportFile(SshBossVectors.bytes(SshBossVectors.plain).decodeToString(), "password", salt, nonce)
            assertEquals(if (fail) "INVALID_FORMAT" else null, result.error)
            probe.assertWiped(); assertTrue(probe.borrowed.last().all { it == 0.toByte() })
            assertContentEquals(ByteArray(16) { 1 }, salt); assertContentEquals(ByteArray(12) { 2 }, nonce)
            result.destroy(); result.bytes?.let { assertTrue(it.all { b -> b == 0.toByte() }) }
        }
        val plain = SshBossTransport(Probe()).exportFile(SshBossVectors.bytes(SshBossVectors.plain).decodeToString(), null, null, null)
        assertNull(plain.error); assertTrue(plain.bytes!!.any { it != 0.toByte() })
        plain.destroy(); assertTrue(plain.bytes.all { it == 0.toByte() })
    }
    @Test fun expandedCredentialColumnsAndOpaqueMaterialRemainByteExactAcrossExportImport() {
        val names = listOf("url", "username", "password", "sshboss_ca_cert_b64", "sshboss_tls_cert_b64", "sshboss_tls_key_b64", "sshboss_cached_hostkeys_b64", "sshboss_transfer_preset_b64", " Future_Field ")
        val values = listOf("webdavs://host:443", "user", "pass", "A".repeat(384 * 1024), "certificate", "PRIVATE_KEY", "hostkeys", "preset", "opaque")
        val material = CredentialMaterialCodec().passwordEncode(names, values)!!
        val source = EntryArray(listOf(EntryObject(mapOf("type" to EntryText("PASSWORD"), "label" to EntryText("session"), "secret" to EntryText(InterchangeEncoding.base32(material)))))).json()
        material.fill(0)
        val codec = SshBossInterchangeCodec()
        val exported = codec.exportPlain(source)!!
        try {
            val imported = codec.importDocument(exported.decodeToString())
            val obj = (EntryJsonText.parse(imported) as EntryArray).values.single() as EntryObject
            val raw = InterchangeEncoding.unbase32((obj["secret"] as EntryText).value)
            val decoded = try { CredentialMaterialCodec().passwordDecode(raw)!! } finally { raw.fill(0) }
            assertEquals(names, decoded.names); assertEquals(values, decoded.values)
        } finally { exported.fill(0) }
    }
}
