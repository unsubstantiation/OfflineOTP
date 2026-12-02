package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class VaultPasswordCredentialsTest {
    private class Derivation : VaultPasswordDerivation {
        var calls = 0
        var raw = ByteArray(64) { it.toByte() }
        override fun argon2id(password: String, salt: ByteArray, memoryKiB: Int, iterations: Int, parallelism: Int): ByteArray {
            calls++; return raw
        }
        override fun pbkdf2(password: String, salt: ByteArray, iterations: Int): ByteArray { calls++; return raw }
    }
    @Test fun splitsArgonAndClearsRawOutputWithoutModifyingBorrowedSalt() {
        val provider = Derivation()
        val salt = ByteArray(16) { 3 }
        val credentials = VaultPasswordCredentials(provider).derive("password", " ARGON2ID ", salt, 32, 1, 1)
        assertContentEquals(ByteArray(32) { it.toByte() }, credentials.keyBytes())
        assertContentEquals(ByteArray(32) { (it + 32).toByte() }, credentials.verifierBytes())
        assertTrue(provider.raw.all { it == 0.toByte() })
        assertTrue(salt.all { it == 3.toByte() })
        credentials.destroy()
        assertFailsWith<IllegalStateException> { credentials.keyBytes() }
    }
    @Test fun legacyPbkdf2KeepsSixteenByteKeyAndVerifier() {
        val provider = Derivation().apply { raw = ByteArray(32) { it.toByte() } }
        val result = VaultPasswordCredentials(provider).authenticate("password", "", ByteArray(8),
            ByteArray(16) { (it + 16).toByte() }, 0, 1, 0)
        assertNotNull(result)
        assertEquals(16, result.keyBytes().size)
        assertTrue(provider.raw.all { it == 0.toByte() })
        result.destroy()
    }
    @Test fun validatedHeaderSelectsCredentialLayoutWithoutSidecarSettings() {
        for (kdf in listOf("argon2id", "pbkdf2")) {
            val header = assertNotNull(VaultProtocol().makeVaultHeader(kdf, ByteArray(16) { 3 }, 32, 1, 1).header)
            val before = header.bytes()
            val provider = Derivation().apply {
                raw = ByteArray(if (kdf == "argon2id") 64 else 32) { it.toByte() }
            }
            val credentials = VaultPasswordCredentials(provider).deriveHeader("password", header)
            assertEquals(if (kdf == "argon2id") 32 else 16, credentials.keyBytes().size)
            assertEquals(1, provider.calls)
            assertContentEquals(before, header.bytes())
            assertTrue(provider.raw.all { it == 0.toByte() })
            credentials.destroy()
        }
    }

    @Test fun descriptorDerivationValidatesBytesBeforeExecutingAndPreservesInput() {
        for (kdf in listOf("argon2id", "pbkdf2")) {
            val bytes = assertNotNull(VaultProtocol().makeVaultHeader(kdf, ByteArray(16) { 3 }, 32, 1, 1).header).bytes()
            val before = bytes.copyOf()
            val provider = Derivation().apply { raw = ByteArray(if (kdf == "argon2id") 64 else 32) { it.toByte() } }
            val credentials = VaultPasswordCredentials(provider).deriveDescriptor("password", bytes)
            try { assertEquals(if (kdf == "argon2id") 32 else 16, credentials.keyBytes().size) }
            finally { credentials.destroy() }
            assertEquals(1, provider.calls)
            assertContentEquals(before, bytes)
            assertTrue(provider.raw.all { it == 0.toByte() })
        }
    }
    @Test fun malformedDescriptorNeverDerivesOrFallsBack() {
        val valid = assertNotNull(VaultProtocol().makeVaultHeader("argon2id", ByteArray(16), 32, 1, 1).header).bytes()
        val malformed = listOf(byteArrayOf(), valid.copyOf(39), valid.copyOf(41)) +
            listOf(0, 8, 9, 10, 11, 12, 16, 20).map { index -> valid.copyOf().also { it[index] = 127 } }
        val provider = Derivation()
        for (bytes in malformed) {
            assertNull(VaultProtocol().vaultDescriptor(bytes).header)
            assertFailsWith<IllegalArgumentException> { VaultPasswordCredentials(provider).deriveDescriptor("password", bytes) }
        }
        assertEquals(0, provider.calls)
    }

    @Test fun mismatchedVerifierNeverReturnsKeyOrRetriesDerivation() {
        for (verifier in listOf(ByteArray(32), ByteArray(31), ByteArray(33))) {
            val provider = Derivation()
            assertNull(VaultPasswordCredentials(provider).authenticate("password", "argon2id", ByteArray(16),
                verifier, 32, 1, 1))
            assertEquals(1, provider.calls)
            assertTrue(provider.raw.all { it == 0.toByte() })
        }
    }
    @Test fun invalidParametersAndUnknownKdfNeverExecuteProvider() {
        val provider = Derivation()
        val owner = VaultPasswordCredentials(provider)
        for (kdf in listOf("unknown", "argon2id", "pbkdf2")) {
            assertFailsWith<IllegalArgumentException> { owner.derive("password", kdf, ByteArray(7), 32, 1, 1) }
        }
        for (password in listOf("", "x".repeat(1025), "\uD800")) {
            assertFailsWith<IllegalArgumentException> { owner.derive(password, "argon2id", ByteArray(16), 32, 1, 1) }
        }
        assertEquals(0, provider.calls)
    }
    @Test fun invalidProviderOutputIsClearedAndCannotBecomeCredentials() {
        for (size in listOf(0, 32, 63, 65)) {
            val provider = Derivation().apply { raw = ByteArray(size) { 9 } }
            assertFailsWith<IllegalArgumentException> {
                VaultPasswordCredentials(provider).derive("password", "argon2id", ByteArray(16), 32, 1, 1)
            }
            assertTrue(provider.raw.all { it == 0.toByte() })
        }
    }
}
