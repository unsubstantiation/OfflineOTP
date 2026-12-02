package com.fairuniversal.offlineotp.domain

import java.nio.file.Files
import java.nio.file.Paths
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class JcaVaultCrypto : VaultCryptoPrimitives {
    override fun pbkdf2(password: ByteArray, salt: ByteArray, iterations: Int): ByteArray {
        val chars = password.decodeToString().toCharArray()
        val spec = PBEKeySpec(chars, salt, iterations, 256)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded }
        finally { chars.fill('\u0000'); spec.clearPassword() }
    }
    private fun cipher(mode: Int, key: ByteArray, nonce: ByteArray, input: ByteArray, aad: ByteArray): ByteArray =
        Cipher.getInstance("AES/GCM/NoPadding").run { init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce)); updateAAD(aad); doFinal(input) }
    override fun seal(key: ByteArray, nonce: ByteArray, plaintext: ByteArray, aad: ByteArray) = cipher(Cipher.ENCRYPT_MODE, key, nonce, plaintext, aad)
    override fun open(key: ByteArray, nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray) = cipher(Cipher.DECRYPT_MODE, key, nonce, ciphertext, aad)
    override fun sha256(input: ByteArray) = MessageDigest.getInstance("SHA-256").digest(input)
    override fun hmacSha256(key: ByteArray, input: ByteArray): ByteArray = Mac.getInstance("HmacSHA256").run { init(SecretKeySpec(key, "HmacSHA256")); doFinal(input) }
    override fun random(count: Int) = ByteArray(count).also { SecureRandom().nextBytes(it) }
}

class VaultCryptoEngineTest {
    @Test fun currentBackupWriterMatchesIndependentVector() { BackupWriterVector.verify(VaultCryptoEngine(JcaVaultCrypto())) }
    private val engine = VaultCryptoEngine(JcaVaultCrypto())
    private fun hex(text: String) = text.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    @Test fun nistGcmVectorAndEmptyPlaintextUseExactNonceCiphertextTagLayout() {
        val key = ByteArray(16); val nonce = ByteArray(12)
        val sealed = engine.seal(ByteArray(16), key, nonce, byteArrayOf())
        assertContentEquals(nonce + hex("0388dace60b6a392f328c2b971b2fe78ab6e47d42cec13bdf53a67b21257bddf"), sealed)
        assertContentEquals(ByteArray(16), engine.open(sealed, key, byteArrayOf()))
        assertContentEquals(nonce + hex("58e2fccefa7e3061367f1d57a4e7455a"), engine.seal(byteArrayOf(), key, nonce, byteArrayOf()))
        assertContentEquals(byteArrayOf(), engine.open(engine.seal(byteArrayOf(), key, nonce, byteArrayOf()), key, byteArrayOf()))
    }
    @Test fun authenticationRejectsEveryTamperedComponentWrongKeyAndWrongAad() {
        val key = ByteArray(32) { it.toByte() }; val aad = "vault-header".encodeToByteArray()
        val sealed = engine.seal("synthetic".encodeToByteArray(), key, ByteArray(12), aad)
        for (index in listOf(0, 12, sealed.lastIndex)) {
            val changed = sealed.copyOf(); changed[index] = (changed[index].toInt() xor 1).toByte()
            assertFails { engine.open(changed, key, aad) }
        }
        assertFails { engine.open(sealed, ByteArray(32), aad) }
        assertFails { engine.open(sealed, key, "other".encodeToByteArray()) }
        assertFails { engine.open(ByteArray(27), key, aad) }
        for (size in listOf(16, 24, 32)) assertContentEquals(byteArrayOf(1), engine.open(engine.seal(byteArrayOf(1), ByteArray(size), ByteArray(12), aad), ByteArray(size), aad))
    }
    @Test fun legacyVaultCredentialsAndCiphertextMatchIndependentGoldenFiles() {
        val credentials = engine.credentials("golden-interop-password", ByteArray(16) { it.toByte() }, 4096)
        try {
            assertEquals("TJU9JVeBdEaFFFYX0KW4XA==", Base64.getEncoder().encodeToString(credentials.verifierBytes()))
            val plain = engine.open(Files.readAllBytes(Paths.get("desktop/src/test/resources/golden/secrets.dat")), credentials.keyBytes(), byteArrayOf())
            assertContentEquals(Files.readAllBytes(Paths.get("desktop/src/test/resources/golden/expected-vault.json")), plain)
            plain.fill(0)
        } finally { credentials.destroy() }
        assertFails { credentials.keyBytes() }
        assertFails { credentials.verifierBytes() }
    }
    @Test fun argonVaultCredentialsPreserveProductionParametersAndGoldenVerifier() {
        val credentials = engine.argon2idCredentials("golden-interop-password", ByteArray(16) { it.toByte() }, 65536, 3, 4)
        try {
            assertEquals("VSf8r3Yzwk4Ho1i1AQA6HstSMmmDSf7kFEcU+T0xw5k=", Base64.getEncoder().encodeToString(credentials.verifierBytes()))
            val plain = engine.open(Files.readAllBytes(Paths.get("desktop/src/test/resources/golden/argon2id-secrets.dat")), credentials.keyBytes(), byteArrayOf())
            assertContentEquals(Files.readAllBytes(Paths.get("desktop/src/test/resources/golden/expected-vault.json")), plain)
            plain.fill(0)
        } finally { credentials.destroy() }
    }
    @Test fun standardHashAndMacVectorsAndConstantTimeComparisonContract() {
        assertContentEquals(hex("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"), engine.sha256("abc".encodeToByteArray()))
        assertContentEquals(hex("b0344c61d8db38535ca8afceaf0bf12b881dc200c9833da726e9376c2e32cff7"), engine.hmacSha256(ByteArray(20) { 11 }, "Hi There".encodeToByteArray()))
        assertTrue(engine.constantTimeEquals(byteArrayOf(), byteArrayOf()))
        assertTrue(engine.constantTimeEquals(byteArrayOf(1, 2), byteArrayOf(1, 2)))
        assertFalse(engine.constantTimeEquals(byteArrayOf(1, 2), byteArrayOf(1, 3)))
        assertFalse(engine.constantTimeEquals(byteArrayOf(1), byteArrayOf(1, 2)))
        assertEquals(32, engine.hmacSha256(byteArrayOf(1), byteArrayOf()).size)
        assertContentEquals(byteArrayOf(), engine.random(0))
        assertEquals(32, engine.random(32).size)
    }
    @Test fun selfContainedVaultAndLocalWrappingVectorsKeepTheirAuthenticatedWireBytes() {
        fun vectors(name: String): List<EntryObject> = ((EntryJsonText.parse(Files.readString(Paths.get("desktop/src/test/resources/golden/$name"))) as EntryObject)["vectors"] as EntryArray).values.map { it as EntryObject }
        fun EntryObject.text(name: String) = (this[name] as EntryText).value
        fun EntryObject.bytes(name: String) = Base64.getDecoder().decode(text(name))
        for (vector in vectors("vault-container.json")) {
            val file = hex(vector.text("fileHex")); val key = hex(vector.text("keyHex")); val aad = file.copyOfRange(0, 40)
            assertEquals(vector.text("plaintext"), engine.open(file.copyOfRange(40, file.size), key, aad).decodeToString())
            assertContentEquals(file.copyOfRange(40, file.size), engine.seal(vector.text("plaintext").encodeToByteArray(), key, file.copyOfRange(40, 52), aad))
            key.fill(0)
        }
        for (vector in vectors("automatic-backup-credentials.json")) {
            val codec = AutomaticBackupCredentials(engine)
            assertContentEquals(vector.bytes("encrypted"), codec.seal(vector.bytes("vaultKey"), vector.bytes("plaintext"), vector.bytes("nonce")))
            assertContentEquals(vector.bytes("plaintext"), codec.open(vector.bytes("vaultKey"), vector.bytes("encrypted")))
        }
        for (vector in vectors("hardware-unlock-envelope.json")) {
            val key = engine.hmacSha256(vector.bytes("prf"), "OfflineOTP hardware unlock key v1".encodeToByteArray())
            val envelope = vector.bytes("envelope"); val headerLength = 6 + vector.bytes("credentialId").size + 32 + 12
            val header = envelope.copyOfRange(0, headerLength)
            try {
                assertContentEquals(vector.bytes("vaultKey"), engine.open(vector.bytes("nonce") + envelope.copyOfRange(headerLength, envelope.size), key, header))
            } finally { key.fill(0) }
        }
        assertContentEquals(hex("093e6d7d16f16f6a4283e9402dfa612abbd40b40def2a345259b5c79e468d2be"), engine.pbkdf2("synthetic 🔑", ByteArray(16) { it.toByte() }, 4096))
    }
    @Test fun invalidParametersFailBeforeExpensiveOperationsAndBorrowedInputsSurvive() {
        val key = ByteArray(32) { 5 }; val nonce = ByteArray(12) { 6 }; val plain = byteArrayOf(7); val aad = byteArrayOf(8)
        val sealed = engine.seal(plain, key, nonce, aad); engine.open(sealed, key, aad)
        assertTrue(key.all { it == 5.toByte() }); assertTrue(nonce.all { it == 6.toByte() })
        assertContentEquals(byteArrayOf(7), plain); assertContentEquals(byteArrayOf(8), aad)
        assertFails { engine.pbkdf2("", ByteArray(16), 1) }
        assertFails { engine.pbkdf2("synthetic", ByteArray(7), 1) }
        assertFails { engine.pbkdf2("synthetic", ByteArray(16), 20_000_001) }
        assertFails { engine.argon2id("synthetic", ByteArray(16), 262145, 3, 4, 32) }
        assertFails { engine.seal(plain, ByteArray(15), nonce, aad) }
        assertFails { engine.seal(plain, key, ByteArray(11), aad) }
        assertFails { engine.random(-1) }
    }
    @Test fun commonContainerCryptoAuthenticatesHeaderNonceCiphertextAndTagForBothKeyLayouts() {
        val owner = VaultContainerCrypto(engine)
        for (kdf in listOf("argon2id", "pbkdf2")) {
            val descriptor = kotlin.test.assertNotNull(VaultProtocol().makeVaultHeader(kdf, ByteArray(16), 32, 1, 1).header).bytes()
            val key = ByteArray(if (kdf == "argon2id") 32 else 16) { it.toByte() }
            val plaintext = "synthetic container document".encodeToByteArray()
            val sealed = owner.seal(plaintext, key, descriptor)
            val bytes = kotlin.test.assertNotNull(sealed.bytes())
            sealed.destroy()
            val opened = owner.open(bytes, key)
            assertContentEquals(plaintext, opened.bytes()); opened.destroy()
            for (offset in listOf(24, 40, 52, bytes.lastIndex)) {
                val altered = bytes.copyOf().also { it[offset] = (it[offset].toInt() xor 1).toByte() }
                val rejected = owner.open(altered, key)
                assertEquals(VaultContainerCryptoFailure.CRYPTO, rejected.failure)
                kotlin.test.assertNull(rejected.bytes())
            }
            assertEquals(VaultContainerCryptoFailure.CRYPTO, owner.open(bytes, ByteArray(key.size) { 99 }).failure)
        }
    }
    private fun passwordOwner(): VaultPasswordOpen = VaultPasswordOpen(VaultPasswordCredentials(object : VaultPasswordDerivation {
        override fun argon2id(password: String, salt: ByteArray, memoryKiB: Int, iterations: Int, parallelism: Int) = engine.argon2id(password, salt, memoryKiB, iterations, parallelism, 64)
        override fun pbkdf2(password: String, salt: ByteArray, iterations: Int) = engine.pbkdf2(password, salt, iterations)
    }), engine)
    @Test fun passwordOpenAuthenticatesLegacyAndPublishesOwnedOutputTogether() {
        val strings = mapOf("auth_salt" to "AAECAwQFBgcICQoLDA0ODw==", "auth_credentials" to "TJU9JVeBdEaFFFYX0KW4XA==")
        val bytes = Files.readAllBytes(Paths.get("desktop/src/test/resources/golden/secrets.dat"))
        val before = bytes.copyOf()
        val owner = passwordOwner()
        val opened = owner.open("golden-interop-password", bytes, strings, mapOf("auth_iterations" to 4096))
        kotlin.test.assertNull(opened.failure)
        val key = kotlin.test.assertNotNull(opened.keyBytes())
        val plaintext = kotlin.test.assertNotNull(opened.plaintextBytes())
        assertContentEquals(engine.open(bytes, key, byteArrayOf()), plaintext)
        key.fill(0); plaintext.fill(0)
        assertTrue(kotlin.test.assertNotNull(opened.keyBytes()).any { it != 0.toByte() })
        opened.destroy(); opened.destroy(); kotlin.test.assertNull(opened.keyBytes()); kotlin.test.assertNull(opened.plaintextBytes())
        assertContentEquals(before, bytes)
        val rejected = owner.open("wrong-password", bytes, strings, mapOf("auth_iterations" to 4096))
        assertEquals(PersistenceReadFailure.AUTHENTICATION_FAILED, rejected.failure)
        kotlin.test.assertNull(rejected.keyBytes()); kotlin.test.assertNull(rejected.plaintextBytes())
        assertEquals(PersistenceReadFailure.CORRUPT, owner.open("password", bytes, emptyMap(), emptyMap()).failure)
    }
    @Test fun passwordContainerOpenIgnoresSidecarsAndNeverFallsBackAfterFailure() {
        val password = "synthetic-password"
        val descriptor = kotlin.test.assertNotNull(VaultProtocol().makeVaultHeader("pbkdf2", ByteArray(16), 0, 32, 0).header)
        val credentials = engine.credentials(password, descriptor.salt(), 32)
        val key = credentials.keyBytes(); credentials.destroy()
        val sealed = VaultContainerCrypto(engine).seal("synthetic".encodeToByteArray(), key, descriptor.bytes())
        key.fill(0)
        val bytes = kotlin.test.assertNotNull(sealed.bytes()); sealed.destroy()
        val owner = passwordOwner()
        val strings = mapOf("auth_kdf" to "unknown", "auth_salt" to "broken")
        val opened = owner.open(password, bytes, strings, mapOf("auth_iterations" to -1))
        assertContentEquals("synthetic".encodeToByteArray(), opened.plaintextBytes()); opened.destroy()
        val wrong = owner.open("wrong-password", bytes, strings, emptyMap())
        assertEquals(PersistenceReadFailure.AUTHENTICATION_FAILED, wrong.failure)
        kotlin.test.assertNull(wrong.keyBytes()); kotlin.test.assertNull(wrong.plaintextBytes())
        bytes[24] = 1
        assertEquals(PersistenceReadFailure.AUTHENTICATION_FAILED, owner.open(password, bytes, strings, emptyMap()).failure)
        bytes[8] = 127
        assertEquals(PersistenceReadFailure.CORRUPT, owner.open(password, bytes, strings, emptyMap()).failure)
        assertEquals(PersistenceReadFailure.AUTHENTICATION_FAILED, owner.open("", bytes, strings, emptyMap()).failure)
    }
    @Test fun vaultCopyPasswordOpenMatchesIndependentBothKdfVectorsWithoutExportingKeys() {
        val root = EntryJsonText.parse(Files.readString(Paths.get("desktop/src/test/resources/golden/vault-container.json"))) as EntryObject
        val owner = passwordOwner()
        for (entry in (root["vectors"] as EntryArray).values) {
            val vector = entry as EntryObject
            fun text(name: String) = (vector[name] as EntryText).value
            val bytes = hex(text("fileHex")); val before = bytes.copyOf()
            val opened = owner.openContainer(text("password"), bytes)
            kotlin.test.assertNull(opened.failure)
            assertContentEquals(text("plaintext").encodeToByteArray(), opened.bytes())
            val copy = kotlin.test.assertNotNull(opened.bytes()); copy.fill(0)
            assertContentEquals(text("plaintext").encodeToByteArray(), opened.bytes())
            opened.destroy(); opened.destroy(); kotlin.test.assertNull(opened.bytes())
            assertContentEquals(before, bytes)
            val wrong = owner.openContainer("wrong-password", bytes)
            assertEquals(VaultContainerCryptoFailure.KEY, wrong.failure); kotlin.test.assertNull(wrong.bytes())
            bytes[24] = (bytes[24].toInt() xor 1).toByte()
            assertEquals(VaultContainerCryptoFailure.KEY, owner.openContainer(text("password"), bytes).failure)
            assertEquals(VaultContainerCryptoFailure.FORMAT, owner.openContainer(text("password"), bytes.copyOf(40)).failure)
        }
        val legacy = Files.readAllBytes(Paths.get("desktop/src/test/resources/golden/secrets.dat"))
        val rejected = owner.openContainer("golden-interop-password", legacy)
        assertEquals(VaultContainerCryptoFailure.FORMAT, rejected.failure); kotlin.test.assertNull(rejected.bytes())
        assertEquals(VaultContainerCryptoFailure.FORMAT, owner.openContainer("", byteArrayOf()).failure)
    }
    @Test fun backupPasswordOpenMatchesIndependentArgonAndLegacyGoldenFiles() {
        val owner = BackupPasswordOpen(engine)
        val current = hex("4f4f545001000100000000000304404142434445464748494a4b4c4d4e4f505152535455565758595a5b282bebdd19d732677ca62ef064bbfaa193d1")
        val opened = owner.open("golden-interop-password", current)
        kotlin.test.assertNull(opened.failure); assertContentEquals("[]".encodeToByteArray(), opened.bytes())
        val copy = kotlin.test.assertNotNull(opened.bytes()); copy.fill(0)
        assertContentEquals("[]".encodeToByteArray(), opened.bytes()); opened.destroy(); opened.destroy(); kotlin.test.assertNull(opened.bytes())
        val legacy = Files.readAllBytes(Paths.get("desktop/src/test/resources/golden/otp_accounts.json.aes"))
        val before = legacy.copyOf()
        val accepted = owner.open("golden-interop-password", legacy)
        val plain = kotlin.test.assertNotNull(accepted.bytes())
        kotlin.test.assertNotNull(EntryDocumentCodec().decode(plain.decodeToString()).document)
        accepted.destroy(); plain.fill(0); assertContentEquals(before, legacy)
        val rejected = owner.open("wrong-password", legacy)
        assertEquals(BackupPasswordOpenFailure.AUTHENTICATION, rejected.failure); kotlin.test.assertNull(rejected.bytes())
        for (offset in listOf(16, 28, legacy.lastIndex)) {
            val altered = legacy.copyOf().also { it[offset] = (it[offset].toInt() xor 1).toByte() }
            val failed = owner.open("golden-interop-password", altered)
            assertEquals(BackupPasswordOpenFailure.AUTHENTICATION, failed.failure); kotlin.test.assertNull(failed.bytes())
        }
    }
    @Test fun backupPasswordPolicyRejectsInvalidHeadersBeforeCryptoAndPreservesCategories() {
        var calls = 0
        val primitives = object : VaultCryptoPrimitives by JcaVaultCrypto() {
            override fun pbkdf2(password: ByteArray, salt: ByteArray, iterations: Int): ByteArray { calls++; error("Must not derive") }
        }
        val owner = BackupPasswordOpen(VaultCryptoEngine(primitives))
        assertEquals(BackupPasswordOpenFailure.PASSWORD, owner.open("", ByteArray(44)).failure)
        assertEquals(BackupPasswordOpenFailure.TRUNCATED, owner.open("password", ByteArray(43)).failure)
        assertEquals(BackupPasswordOpenFailure.ITERATIONS, owner.open("password", ByteArray(44)).failure)
        assertEquals(BackupPasswordOpenFailure.TOO_LARGE, owner.open("password", ByteArray(VaultProtocol.MAX_DOCUMENT_BYTES + 1)).failure)
        val argon = kotlin.test.assertNotNull(VaultProtocol().makeBackupHeader(ByteArray(16), 32, 1, 1).header).bytes() + ByteArray(28)
        argon[4] = 127
        assertEquals(BackupPasswordOpenFailure.VERSION, owner.open("password", argon).failure)
        argon[4] = 1; argon[5] = 127
        assertEquals(BackupPasswordOpenFailure.PARAMETERS, owner.open("password", argon).failure)
        assertEquals(BackupPasswordOpenFailure.PARAMETERS, owner.open("password", "OTPVLT\r\n".encodeToByteArray() + ByteArray(70)).failure)
        assertEquals(0, calls)
    }
    @Test fun deterministicBackupGoldenBytesAreVerifiedInKotlinWithoutNativeWriterApis() {
        val plain = Files.readAllBytes(Paths.get("desktop/src/test/resources/golden/expected-vault.json"))
        val key = engine.pbkdf2("golden-interop-password", ByteArray(12) { (it + 0x20).toByte() }, 140000)
        try {
            val sealed = engine.seal(plain, key, ByteArray(12) { (it + 0x30).toByte() }, byteArrayOf())
            try {
                val header = byteArrayOf(0, 2, 0x22, 0xe0.toByte()) + ByteArray(12) { (it + 0x20).toByte() }
                assertContentEquals(Files.readAllBytes(Paths.get("desktop/src/test/resources/golden/otp_accounts.json.aes")), header + sealed)
            } finally { sealed.fill(0) }
        } finally { key.fill(0) }
        val real = VaultBackupEncryption(engine)
        var entropy = 0
        val deterministic = object : BackupEncryption by real {
            override fun random(count: Int): ByteArray {
                entropy++
                return ByteArray(count) { (it + if (entropy == 1) 0x40 else 0x50).toByte() }
            }
        }
        val result = EncryptedBackupWriter(deterministic).seal("golden-interop-password", plain.decodeToString())
        try {
            assertContentEquals(Files.readAllBytes(Paths.get("desktop/src/test/resources/golden/argon2id-otp_accounts.json.aes")), result)
            assertEquals(2, entropy)
        } finally { result.fill(0); plain.fill(0) }
    }
    @Test fun explicitPre063BackupMatchesIndependentVectorAndNeverBecomesAutomaticFallback() {
        val root = EntryJsonText.parse(Files.readString(Paths.get("desktop/src/test/resources/golden/full-backup-restore.json"))) as EntryObject
        val vector = (root["vectors"] as EntryArray).values.map { it as EntryObject }.first { (it["variant"] as EntryText).value == "pre063" }
        fun text(name: String) = (vector[name] as EntryText).value
        val bytes = hex(text("dataHex")); val before = bytes.copyOf()
        val owner = BackupPasswordOpen(engine)
        val opened = owner.openPre063(text("password"), bytes)
        kotlin.test.assertNull(opened.failure)
        assertContentEquals(text("plaintext").encodeToByteArray(), opened.bytes())
        val copy = kotlin.test.assertNotNull(opened.bytes()); copy.fill(0)
        assertContentEquals(text("plaintext").encodeToByteArray(), opened.bytes())
        opened.destroy(); opened.destroy(); kotlin.test.assertNull(opened.bytes()); assertContentEquals(before, bytes)
        assertTrue(owner.open(text("password"), bytes).failure != null)
        val wrong = owner.openPre063("wrong-password", bytes)
        assertEquals(BackupPasswordOpenFailure.AUTHENTICATION, wrong.failure); kotlin.test.assertNull(wrong.bytes())
        for (offset in listOf(0, 12, bytes.lastIndex)) {
            val changed = bytes.copyOf().also { it[offset] = (it[offset].toInt() xor 1).toByte() }
            val rejected = owner.openPre063(text("password"), changed)
            assertTrue(rejected.failure != null); kotlin.test.assertNull(rejected.bytes())
        }
    }
    @Test fun pre063RejectsModernFormatsBeforeHashingAndClearsPasswordAndKeyAfterCryptoFailure() {
        var calls = 0; var passwordBytes = byteArrayOf(); val rawKey = ByteArray(32) { 5 }
        val owner = BackupPasswordOpen(VaultCryptoEngine(object : VaultCryptoPrimitives by JcaVaultCrypto() {
            override fun sha256(input: ByteArray): ByteArray { calls++; passwordBytes = input; return rawKey }
            override fun open(key: ByteArray, nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray = error("Uncertain authentication")
        }))
        val modern = kotlin.test.assertNotNull(VaultProtocol().makeBackupHeader(ByteArray(16), 32, 1, 1).header).bytes() + ByteArray(28)
        assertEquals(BackupPasswordOpenFailure.PARAMETERS, owner.openPre063("password", modern).failure)
        assertEquals(BackupPasswordOpenFailure.PARAMETERS, owner.openPre063("password", ByteArray(28)).failure)
        assertEquals(BackupPasswordOpenFailure.PASSWORD, owner.openPre063("", ByteArray(29)).failure)
        assertEquals(0, calls)
        val failed = owner.openPre063("password", ByteArray(29))
        assertEquals(BackupPasswordOpenFailure.AUTHENTICATION, failed.failure); kotlin.test.assertNull(failed.bytes())
        assertEquals(1, calls); assertTrue(rawKey.all { it == 0.toByte() }); assertTrue(passwordBytes.all { it == 0.toByte() })
    }
    @Test fun wholeCredentialOperationsUseRealArgonAndAuthenticatePublishedSettings() {
        class Bytes : PersistenceByteStore {
            var value: ByteArray? = null
            override fun exists() = PersistenceFlag(value != null)
            override fun read() = kotlin.test.assertNotNull(value).copyOf()
            override fun writeAtomic(bytes: ByteArray) { value = bytes.copyOf() }
        }
        val passwords = VaultPasswordCredentials(object : VaultPasswordDerivation {
            override fun argon2id(password: String, salt: ByteArray, memoryKiB: Int, iterations: Int, parallelism: Int) = engine.argon2id(password, salt, memoryKiB, iterations, parallelism, 64)
            override fun pbkdf2(password: String, salt: ByteArray, iterations: Int) = engine.pbkdf2(password, salt, iterations)
        })
        val owner = VaultPasswordOperations(engine, passwords, VaultPersistenceExecutor(engine))
        val vault = Bytes(); val backup = Bytes(); var capturedStrings = emptyMap<String, String>(); var capturedIntegers = emptyMap<String, Int>()
        val captured = object : VaultCredentialPublication {
            override fun publish(strings: Map<String, String>, integers: Map<String, Int>) { capturedStrings = strings; capturedIntegers = integers }
        }
        val created = owner.create("original", "[]", vault, backup, captured)
        kotlin.test.assertNull(created.failure)
        val verified = kotlin.test.assertNotNull(VaultStoredPasswordCredentials(passwords).authenticate("original", capturedStrings, capturedIntegers))
        verified.destroy()
        val before = kotlin.test.assertNotNull(vault.value).copyOf()
        val changed = owner.rekey("original", "replacement", vault, backup, capturedStrings, capturedIntegers.mapValues { it.value.toLong() }, captured)
        kotlin.test.assertNull(changed.failure); kotlin.test.assertNull(changed.readFailure)
        assertContentEquals(before, backup.value)
        val key = kotlin.test.assertNotNull(changed.keyBytes())
        val opened = VaultContainerCrypto(engine).open(kotlin.test.assertNotNull(vault.value), key)
        assertContentEquals("[]".encodeToByteArray(), opened.bytes()); opened.destroy(); key.fill(0); changed.destroy()
        val updated = kotlin.test.assertNotNull(VaultStoredPasswordCredentials(passwords).authenticate("replacement", capturedStrings, capturedIntegers))
        updated.destroy()
    }
}
