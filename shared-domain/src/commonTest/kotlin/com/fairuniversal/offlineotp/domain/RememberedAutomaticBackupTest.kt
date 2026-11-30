package com.fairuniversal.offlineotp.domain

import kotlin.test.*

/** Sequencing probes only; real authentication is covered by JCA and Apple credential tests. */
class RememberedAutomaticBackupTest {
    private class Crypto : VaultCryptoPrimitives {
        var onRandom: () -> Unit = {}
        override fun random(count: Int) = ByteArray(count) { 7 }.also { onRandom() }
        override fun hmacSha256(key: ByteArray, input: ByteArray) = ByteArray(32)
        override fun seal(key: ByteArray, nonce: ByteArray, plaintext: ByteArray, aad: ByteArray) = plaintext + ByteArray(16)
        override fun open(key: ByteArray, nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray) = ciphertext.copyOfRange(0, ciphertext.size - 16)
        override fun pbkdf2(password: ByteArray, salt: ByteArray, iterations: Int): ByteArray = error("Not used")
        override fun sha256(input: ByteArray): ByteArray = error("Not used")
    }
    private class Store : BackupCredentialRecord {
        var bytes: ByteArray? = null; var writes = 0; var removes = 0; var corruptRead = false
        var onWrite: () -> Unit = {}
        override fun exists() = PersistenceFlag(bytes != null)
        override fun hasPending() = PersistenceFlag(false)
        override fun read() = checkNotNull(bytes).copyOf().also { if (corruptRead) it[it.lastIndex]++ }
        override fun writeAtomic(bytes: ByteArray) { writes++; this.bytes = bytes.copyOf(); onWrite() }
        override fun remove() { removes++; bytes = null }
    }
    private val crypto = Crypto()
    private val codec = AutomaticBackupCredentials(VaultCryptoEngine(crypto))
    private val credentials = AutomaticBackupCredentialService(codec)
    private val owner = RememberedAutomaticBackup(credentials)
    private val store = Store()
    private val key = ByteArray(32) { 3 }
    private val config = checkNotNull(AutomaticBackupConfigurationCodec().create("/synthetic", "secret", 15, 10, false, null))
    private var permitted = true
    private val admission = object : BackupWorkAdmission { override fun active() = permitted }
    private var validations = 0
    private val location = object : AutomaticBackupConfigurationLocation {
        override fun validate(configuration: AutomaticBackupConfigurationRecord) { validations++; assertEquals(config.document(), configuration.document()) }
    }
    @Test fun typedSaveLoadUsesValidatedConfigurationAndNeverMutatesBorrowedKey() {
        owner.save(store, key, config, location, admission)
        assertEquals(config.document(), assertNotNull(owner.load(store, key, location)).document())
        assertEquals(2, validations); assertEquals(1, store.writes); assertEquals(0, store.removes)
        assertTrue(key.all { it == 3.toByte() })
        assertEquals("RememberedAutomaticBackup(redacted)", owner.toString())
    }
    @Test fun missingAndMalformedRecordsNeverReachLocationOrDeleteAnything() {
        assertNull(owner.load(store, key, location)); assertEquals(0, validations)
        val malformed = config.document().dropLast(1) + ",\"requiresSigning\":true}"
        store.bytes = codec.sealRandom(key, malformed.encodeToByteArray())
        val before = store.bytes!!.copyOf()
        assertFails { owner.load(store, key, location) }
        assertContentEquals(before, store.bytes); assertEquals(0, validations); assertEquals(0, store.removes)
    }
    @Test fun locationFailureOnLoadPreservesAuthenticatedRecord() {
        owner.save(store, key, config, location, admission)
        val before = store.bytes!!.copyOf()
        assertFails { owner.load(store, key, object : AutomaticBackupConfigurationLocation {
            override fun validate(configuration: AutomaticBackupConfigurationRecord) { error("Unresolvable bookmark") }
        }) }
        assertContentEquals(before, store.bytes); assertEquals(1, store.writes); assertEquals(0, store.removes)
    }
    @Test fun revokedAdmissionBeforeAndDuringResolutionNeverOverwritesExistingRecord() {
        owner.save(store, key, config, location, admission)
        val before = store.bytes!!.copyOf()
        permitted = false
        assertFails { owner.save(store, key, config, location, admission) }
        assertEquals(1, validations)
        permitted = true
        assertFails { owner.save(store, key, config, object : AutomaticBackupConfigurationLocation {
            override fun validate(configuration: AutomaticBackupConfigurationRecord) { permitted = false }
        }, admission) }
        assertContentEquals(before, store.bytes); assertEquals(1, store.writes); assertEquals(0, store.removes)
    }
    @Test fun revocationInsideCryptoIsCheckedAgainAtThePersistenceMutation() {
        owner.save(store, key, config, location, admission)
        val before = store.bytes!!.copyOf()
        crypto.onRandom = { permitted = false }
        assertFails { owner.save(store, key, config, location, admission) }
        assertContentEquals(before, store.bytes); assertEquals(1, store.writes); assertEquals(0, store.removes)
    }
    @Test fun failedLocationBeforeSaveAndRevocationDuringWriteNeverDeleteOrClaimSuccess() {
        owner.save(store, key, config, location, admission)
        val before = store.bytes!!.copyOf()
        assertFails { owner.save(store, key, config, object : AutomaticBackupConfigurationLocation {
            override fun validate(configuration: AutomaticBackupConfigurationRecord) { error("Location failed") }
        }, admission) }
        assertContentEquals(before, store.bytes); assertEquals(1, store.writes)
        store.onWrite = { permitted = false }
        assertFails { owner.save(store, key, config, location, admission) }
        assertNotNull(store.bytes); assertEquals(2, store.writes); assertEquals(0, store.removes)
    }
    @Test fun badReadbackFailsWithoutDeletingAmbiguousSavedRecord() {
        store.corruptRead = true
        assertFails { owner.save(store, key, config, location, admission) }
        assertEquals(1, store.writes); assertNotNull(store.bytes); assertEquals(0, store.removes)
    }
}
