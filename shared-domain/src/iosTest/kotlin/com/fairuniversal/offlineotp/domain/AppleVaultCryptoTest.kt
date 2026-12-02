package com.fairuniversal.offlineotp.domain

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Must execute on Apple CI; host JVM vectors do not prove provider linkage or native behavior. */
class AppleVaultCryptoTest {
    @Test fun currentBackupWriterMatchesIndependentVector() { BackupWriterVector.verify(VaultCryptoEngine(AppleVaultCryptoPrimitives())) }
    @Test fun storedCredentialAuthenticationUsesCommonPolicyWithAppleDerivation() {
        val engine = IosVaultCrypto()
        val salt = ByteArray(16) { it.toByte() }
        val verifier = hex("4c953d255781744685145617d0a5b85c")
        val accepted = assertNotNull(engine.authenticateCredentials("golden-interop-password", " PBKDF2 ",
            salt, verifier, 0, 4096, 0))
        try { assertContentEquals(verifier, accepted.verifierBytes()) } finally { accepted.destroy() }
        assertNull(engine.authenticateCredentials("wrong-password", "pbkdf2", salt, verifier, 0, 4096, 0))
        assertFails { engine.authenticateCredentials("golden-interop-password", "unknown", salt, verifier, 0, 4096, 0) }
        assertFails { engine.authenticateCredentials("golden-interop-password", "pbkdf2", salt, verifier, 0, 0, 0) }
    }
    @Test fun freshProvisionStagesCurrentPolicyAndCanAuthenticateWithAppleExecution() {
        val engine = IosVaultCrypto()
        val provision = engine.provisionCredentials("fresh-password")
        try {
            assertEquals("argon2id", provision.strings["auth_kdf"])
            assertEquals(65536, provision.integers["auth_memory_kib"])
            val salt = InterchangeEncoding.unbase64(provision.strings.getValue("auth_salt").replace('-', '+').replace('_', '/'))
            val verifier = InterchangeEncoding.unbase64(provision.strings.getValue("auth_credentials").replace('-', '+').replace('_', '/'))
            try {
                assertEquals(16, salt.size)
                val accepted = assertNotNull(engine.authenticateCredentials("fresh-password", "argon2id", salt, verifier, 65536, 3, 4))
                val expectedKey = provision.keyBytes()
                val actualKey = accepted.keyBytes()
                try { assertContentEquals(expectedKey, actualKey) }
                finally { expectedKey.fill(0); actualKey.fill(0); accepted.destroy() }
            } finally { salt.fill(0); verifier.fill(0) }
        } finally { provision.destroy() }
        assertTrue(runCatching { provision.keyBytes() }.isFailure)
    }
    @Test fun storedSettingsRoundTripUsesCommonDecodingAndDefaultsWithAppleDerivation() {
        val engine = IosVaultCrypto()
        val strings = mapOf("auth_salt" to "AAECAwQFBgcICQoLDA0ODw==",
            "auth_credentials" to "TJU9JVeBdEaFFFYX0KW4XA==")
        val accepted = assertNotNull(engine.authenticateSettings("golden-interop-password", strings,
            mapOf("auth_iterations" to 4096)))
        try { assertContentEquals(hex("4c953d255781744685145617d0a5b85c"), accepted.verifierBytes()) }
        finally { accepted.destroy() }
        assertNull(engine.authenticateSettings("wrong-password", strings, mapOf("auth_iterations" to 4096)))
        assertFails { engine.authenticateSettings("golden-interop-password", strings - "auth_salt", emptyMap()) }
    }
    @Test fun settingsHeaderBridgeUsesCommonDefaultsAndRejectsInvalidMetadata() {
        val engine = IosVaultCrypto()
        val strings = mapOf("auth_salt" to "AAECAwQFBgcICQoLDA0ODw==")
        val header = engine.headerFromSettings(strings, emptyMap())
        assertContentEquals(hex("4f5450564c540d0a01010200000000000000753000000000000102030405060708090a0b0c0d0e0f"), header)
        assertFails { engine.headerFromSettings(strings + ("auth_kdf" to "unknown"), emptyMap()) }
        assertFails { engine.headerFromSettings(strings, mapOf("auth_iterations" to 0)) }
    }
    @Test fun containerFramingBridgeRoundTripAndAuthenticatedHeaderRejection() {
        val engine = IosVaultCrypto()
        val header = assertNotNull(VaultProtocol().makeVaultHeader("argon2id", ByteArray(16), 32, 1, 1).header).bytes()
        val key = ByteArray(32)
        val sealed = engine.sealContainer(byteArrayOf(1, 2, 3), key, header)
        val bytes = assertNotNull(sealed.bytes()); sealed.destroy()
        val opened = engine.openContainer(bytes, key)
        try { assertContentEquals(byteArrayOf(1, 2, 3), opened.bytes()) } finally { opened.destroy() }
        bytes[24] = 1
        val rejected = engine.openContainer(bytes, key)
        assertEquals(VaultContainerCryptoFailure.CRYPTO, rejected.failure); assertNull(rejected.bytes())
    }
    @Test fun passwordOpenBridgeIgnoresInvalidContainerSidecarIncludingWideIntegers() {
        val engine = IosVaultCrypto()
        val descriptor = assertNotNull(VaultProtocol().makeVaultHeader("pbkdf2", ByteArray(16), 0, 32, 0).header)
        val credentials = engine.credentials("password", descriptor.salt(), 32)
        val key = credentials.keyBytes(); credentials.destroy()
        val sealed = engine.sealContainer(byteArrayOf(1, 2, 3), key, descriptor.bytes())
        key.fill(0)
        val bytes = assertNotNull(sealed.bytes()); sealed.destroy()
        val opened = engine.openPassword("password", bytes, mapOf("auth_kdf" to "unknown"),
            mapOf("auth_iterations" to Long.MAX_VALUE))
        try {
            assertNull(opened.failure); assertContentEquals(byteArrayOf(1, 2, 3), opened.plaintextBytes())
            assertEquals(16, assertNotNull(opened.keyBytes()).size)
        } finally { opened.destroy() }
        val rejected = engine.openPassword("wrong-password", bytes, emptyMap(), emptyMap())
        assertEquals(PersistenceReadFailure.AUTHENTICATION_FAILED, rejected.failure)
        assertNull(rejected.keyBytes()); assertNull(rejected.plaintextBytes())
    }
    @Test fun plaintextOnlyVaultCopyPasswordBridgeMatchesIndependentVector() {
        val bytes = hex("4f5450564c540d0a01010200000000000000100000000000000102030405060708090a0b0c0d0e0fa0a1a2a3a4a5a6a7a8a9aaab78a4ab0662cd6bdb069a03992967e0483b06")
        val engine = IosVaultCrypto()
        val opened = engine.openContainerPassword("synthetic-container-password", bytes)
        try { assertNull(opened.failure); assertContentEquals("[]".encodeToByteArray(), opened.bytes()) }
        finally { opened.destroy() }
        assertNull(opened.bytes())
        val wrong = engine.openContainerPassword("wrong-password", bytes)
        assertEquals(VaultContainerCryptoFailure.KEY, wrong.failure); assertNull(wrong.bytes())
        val malformed = engine.openContainerPassword("synthetic-container-password", bytes.copyOf(40))
        assertEquals(VaultContainerCryptoFailure.FORMAT, malformed.failure); assertNull(malformed.bytes())
    }
    @Test fun backupPasswordBridgeMatchesIndependentCurrentVectorAndRejectsWrongPassword() {
        val engine = IosVaultCrypto()
        val bytes = hex("4f4f545001000100000000000304404142434445464748494a4b4c4d4e4f505152535455565758595a5b282bebdd19d732677ca62ef064bbfaa193d1")
        val opened = engine.openBackupPassword("golden-interop-password", bytes)
        try { assertNull(opened.failure); assertContentEquals("[]".encodeToByteArray(), opened.bytes()) }
        finally { opened.destroy() }
        assertNull(opened.bytes())
        val wrong = engine.openBackupPassword("wrong-password", bytes)
        assertEquals(BackupPasswordOpenFailure.AUTHENTICATION, wrong.failure); assertNull(wrong.bytes())
    }
    @Test fun freshBackupWriterBridgeUsesCurrentHeaderAndRoundTripsThroughCommonReader() {
        val engine = IosVaultCrypto()
        val result = engine.sealFreshBackup("synthetic-password", "[]")
        val bytes = assertNotNull(result.bytes()); result.destroy()
        val header = assertNotNull(VaultProtocol().backupHeader(bytes, bytes.size).header)
        assertEquals(65536, header.memoryKiB); assertEquals(3, header.iterations); assertEquals(4, header.parallelism)
        val opened = engine.openBackupPassword("synthetic-password", bytes)
        try { assertNull(opened.failure); assertContentEquals("[]".encodeToByteArray(), opened.bytes()) }
        finally { opened.destroy() }
        assertEquals(BackupWriteFailure.PASSWORD, engine.sealFreshBackup("", "[]").failure)
    }
    @Test fun explicitPre063BridgeRoundTripsAndRejectsWrongPassword() {
        val engine = IosVaultCrypto()
        val key = engine.sha256("synthetic-password".encodeToByteArray())
        val bytes = try { engine.seal("[]".encodeToByteArray(), key, ByteArray(12), byteArrayOf()) }
            finally { key.fill(0) }
        val opened = engine.openPre063Backup("synthetic-password", bytes)
        try { assertNull(opened.failure); assertContentEquals("[]".encodeToByteArray(), opened.bytes()) }
        finally { opened.destroy() }
        val rejected = engine.openPre063Backup("wrong-password", bytes)
        assertEquals(BackupPasswordOpenFailure.AUTHENTICATION, rejected.failure); assertNull(rejected.bytes())
        assertEquals(BackupPasswordOpenFailure.PARAMETERS, engine.openPre063Backup("password", ByteArray(28)).failure)
    }
    @Test fun persistenceKeyOpenAndSnapshotValidateRealAppleContainer() {
        val crypto = IosVaultCrypto(); val key = ByteArray(16)
        val header = assertNotNull(VaultProtocol().makeVaultHeader("pbkdf2", ByteArray(16), 0, 1, 0).header).bytes()
        val sealed = crypto.sealContainer("[]".encodeToByteArray(), key, header)
        val bytes = assertNotNull(sealed.bytes()); sealed.destroy()
        val store = object : PersistenceByteStore {
            override fun exists() = PersistenceFlag(true)
            override fun read() = bytes.copyOf()
            override fun writeAtomic(bytes: ByteArray) { error("No read operation may write") }
        }
        val owner = IosVaultPersistence()
        val opened = owner.openWithKey(key, store)
        assertNull(opened.failure); assertEquals("[]", opened.document)
        val snapshot = owner.snapshot(key, store)
        try { assertNull(snapshot.failure); assertContentEquals(bytes, snapshot.bytes()) }
        finally { snapshot.destroy() }
        val rejected = owner.snapshot(ByteArray(16) { 1 }, store)
        assertEquals(PersistenceReadFailure.AUTHENTICATION_FAILED, rejected.failure); assertNull(rejected.bytes())
    }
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
