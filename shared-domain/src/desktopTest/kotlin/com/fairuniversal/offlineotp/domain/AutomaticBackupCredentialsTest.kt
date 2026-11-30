package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class AutomaticBackupCredentialsTest {
    private val codec = AutomaticBackupCredentials(VaultCryptoEngine(JcaVaultCrypto()))
    private val key = ByteArray(32) { 3 }
    private val document = """{"version":1,"folder":"/synthetic","password":"secret","minutes":15,"keep":10}"""
    private class Record : BackupCredentialRecord {
        var bytes: ByteArray? = null; var pending = false
        var failBefore = false; var failAfter = false; var corrupt = false
        var deletes = 0; var writes = 0
        override fun exists() = PersistenceFlag(bytes != null)
        override fun hasPending() = PersistenceFlag(pending)
        override fun read() = checkNotNull(bytes).copyOf()
        override fun writeAtomic(bytes: ByteArray) {
            writes++; check(!failBefore)
            this.bytes = bytes.copyOf().also { if (corrupt) it[it.lastIndex]++ }
            check(!failAfter)
        }
        override fun remove() { deletes++; bytes = null }
    }
    @Test fun typedOwnerAuthenticatesBeforeLocationAndPreservesWrongKeyAndCorruptRecords() {
        val owner = RememberedAutomaticBackup(AutomaticBackupCredentialService(codec))
        val store = Record(); var locations = 0
        val location = object : AutomaticBackupConfigurationLocation {
            override fun validate(configuration: AutomaticBackupConfigurationRecord) { locations++ }
        }
        val configuration = assertNotNull(AutomaticBackupConfigurationCodec().decode(document))
        owner.save(store, key, configuration, location, object : BackupWorkAdmission { override fun active() = true })
        val saved = assertNotNull(store.bytes).copyOf()
        assertEquals(document, assertNotNull(owner.load(store, key, location)).document())
        assertEquals(2, locations)
        assertFails { owner.load(store, ByteArray(32), location) }
        assertEquals(2, locations); assertContentEquals(saved, store.bytes)
        store.bytes = saved.copyOf().also { it[it.lastIndex]++ }
        val corrupt = assertNotNull(store.bytes).copyOf()
        assertFails { owner.load(store, key, location) }
        assertEquals(2, locations); assertContentEquals(corrupt, store.bytes)
        assertEquals(0, store.deletes)
    }
    @Test fun formatAuthenticatesEveryByteAndRejectsWrongKeysAndLengths() {
        val plain = document.encodeToByteArray(); val record = codec.seal(key, plain, ByteArray(12))
        assertContentEquals(plain, codec.open(key, record))
        for (index in record.indices) {
            val changed = record.copyOf().also { it[index] = (it[index].toInt() xor 1).toByte() }
            assertFails { codec.open(key, changed) }
        }
        assertFails { codec.open(ByteArray(32), record) }
        assertFails { codec.open(key, ByteArray(32)) }
        assertFails { codec.seal(key, byteArrayOf(), ByteArray(12)) }
        assertFails { codec.seal(key, ByteArray(65537), ByteArray(12)) }
        assertFails { codec.seal(ByteArray(31), plain, ByteArray(12)) }
        assertFails { codec.seal(key, plain, ByteArray(11)) }
        assertContentEquals(document.encodeToByteArray(), plain)
        assertTrue(key.all { it == 3.toByte() })
    }
    @Test fun serviceValidatesThenSavesReadsAndExplicitlyForgetsWithoutLeakingPlaintext() {
        val service = AutomaticBackupCredentialService(codec); val store = Record()
        assertNull(service.load(store, key))
        service.save(store, key, document)
        assertEquals(AutomaticBackupConfigurationCodec().canonical(document), service.load(store, key))
        assertFalse(store.bytes!!.decodeToString().contains("secret"))
        assertFails { service.load(store, ByteArray(32)) }
        assertEquals(0, store.deletes); assertNotNull(store.bytes)
        service.forget(store); assertEquals(1, store.deletes); assertNull(store.bytes)
    }
    @Test fun authenticatedMalformedConfigAndInvalidUtf8ArePreservedAndRejected() {
        val service = AutomaticBackupCredentialService(codec); val store = Record()
        for (plain in listOf("{}".encodeToByteArray(), byteArrayOf(0xff.toByte()))) {
            store.bytes = codec.sealRandom(key, plain)
            val prior = store.bytes!!.copyOf()
            assertFails { service.load(store, key) }
            assertContentEquals(prior, store.bytes); assertEquals(0, store.deletes)
        }
        assertFails { service.save(store, key, "{}") }; assertEquals(0, store.writes)
    }
    @Test fun uncertainWriteAndCorruptReadbackNeverDeleteOrClaimSuccess() {
        for (mode in 0..2) {
            val store = Record().also { it.failBefore = mode == 0; it.failAfter = mode == 1; it.corrupt = mode == 2 }
            assertFails { AutomaticBackupCredentialService(codec).save(store, key, document) }
            assertEquals(0, store.deletes)
            if (mode > 0) assertNotNull(store.bytes)
        }
        val store = Record().also { it.pending = true }
        assertFails { AutomaticBackupCredentialService(codec).save(store, key, document) }
        assertEquals(0, store.writes)
    }
}
