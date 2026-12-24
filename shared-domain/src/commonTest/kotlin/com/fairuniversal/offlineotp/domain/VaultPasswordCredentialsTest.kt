package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class VaultPasswordCredentialsTest {
    private class Derivation(var raw: ByteArray = ByteArray(64) { it.toByte() }) : VaultPasswordDerivation {
        var calls = 0
        override fun argon2id(password: String, salt: ByteArray, memoryKiB: Int, iterations: Int, parallelism: Int): ByteArray {
            calls++; return raw
        }
    }
    private val header = assertNotNull(VaultProtocol().makeVaultHeader(ByteArray(16) { 3 }, 32, 1, 1).header)

    @Test fun theKeyIsTheLowerHalfAndTheRawOutputIsCleared() {
        val provider = Derivation()
        val before = header.bytes()
        val credentials = VaultPasswordCredentials(provider).derive("password", header)
        assertContentEquals(ByteArray(32) { it.toByte() }, credentials.keyBytes())
        assertEquals(1, provider.calls)
        assertTrue(provider.raw.all { it == 0.toByte() })
        assertContentEquals(before, header.bytes())
        credentials.destroy()
        assertFailsWith<IllegalStateException> { credentials.keyBytes() }
    }
    @Test fun invalidPasswordsNeverExecuteTheProvider() {
        val provider = Derivation()
        for (password in listOf("", "x".repeat(1025), "\uD800")) {
            assertFailsWith<IllegalArgumentException> { VaultPasswordCredentials(provider).derive(password, header) }
        }
        assertEquals(0, provider.calls)
    }
    @Test fun aBackupHeaderIsNotAVaultHeader() {
        val provider = Derivation()
        val pbkdf2 = assertNotNull(VaultProtocol().backupHeader(byteArrayOf(0, 0, 0, 1) + ByteArray(12), 60).header)
        assertFailsWith<IllegalArgumentException> { VaultPasswordCredentials(provider).derive("password", pbkdf2) }
        assertEquals(0, provider.calls)
    }
    @Test fun invalidProviderOutputIsClearedAndCannotBecomeCredentials() {
        for (size in listOf(0, 32, 63, 65)) {
            val provider = Derivation(ByteArray(size) { 9 })
            assertFailsWith<IllegalArgumentException> { VaultPasswordCredentials(provider).derive("password", header) }
            assertTrue(provider.raw.all { it == 0.toByte() })
        }
    }
}
