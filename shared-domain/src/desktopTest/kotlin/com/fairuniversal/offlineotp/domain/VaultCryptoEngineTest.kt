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
}
