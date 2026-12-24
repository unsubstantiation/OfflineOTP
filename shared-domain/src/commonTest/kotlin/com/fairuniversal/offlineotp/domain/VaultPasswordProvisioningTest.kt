package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class VaultPasswordProvisioningTest {
    private class Derivation : VaultPasswordDerivation {
        var calls = 0
        var fail = false
        val raw = ByteArray(64) { it.toByte() }
        override fun argon2id(password: String, salt: ByteArray, memoryKiB: Int, iterations: Int, parallelism: Int): ByteArray {
            calls++
            assertEquals("password", password)
            assertContentEquals(ByteArray(16) { it.toByte() }, salt)
            assertEquals(65536, memoryKiB); assertEquals(3, iterations); assertEquals(4, parallelism)
            if (fail) error("derivation failed")
            return raw
        }
    }
    @Test fun stagesTheContainerHeaderAndOwnsDestroyableKey() {
        val provider = Derivation()
        val salt = ByteArray(16) { it.toByte() }
        var entropyCalls = 0
        val result = VaultPasswordProvisioning(VaultPasswordCredentials(provider)) { count ->
            assertEquals(16, count); entropyCalls++; salt
        }.provision("password")
        assertEquals(1, entropyCalls); assertEquals(1, provider.calls)
        val header = assertNotNull(VaultProtocol().vaultDescriptor(result.headerBytes()).header)
        assertContentEquals(ByteArray(16) { it.toByte() }, header.salt())
        assertEquals(65536, header.memoryKiB); assertEquals(3, header.iterations); assertEquals(4, header.parallelism)
        assertContentEquals(ByteArray(32) { it.toByte() }, result.keyBytes())
        assertTrue(salt.all { it == 0.toByte() }); assertTrue(provider.raw.all { it == 0.toByte() })
        val copy = result.keyBytes(); copy.fill(0)
        assertEquals(1, result.keyBytes()[1].toInt())
        assertEquals("VaultPasswordProvision(redacted)", result.toString())
        result.destroy(); result.destroy()
        assertFailsWith<IllegalStateException> { result.keyBytes() }
    }
    @Test fun invalidEntropyOrPasswordNeverDerivesAndClearsSalt() {
        for (size in listOf(0, 15, 17)) {
            val provider = Derivation(); val salt = ByteArray(size) { 9 }
            assertFailsWith<IllegalArgumentException> {
                VaultPasswordProvisioning(VaultPasswordCredentials(provider)) { salt }.provision("password")
            }
            assertEquals(0, provider.calls); assertTrue(salt.all { it == 0.toByte() })
        }
        val provider = Derivation(); val salt = ByteArray(16) { 9 }
        assertFailsWith<IllegalArgumentException> {
            VaultPasswordProvisioning(VaultPasswordCredentials(provider)) { salt }.provision("")
        }
        assertEquals(0, provider.calls); assertTrue(salt.all { it == 0.toByte() })
    }
    @Test fun failedDerivationReturnsNoStageAndClearsOwnedSalt() {
        val provider = Derivation().apply { fail = true }; val salt = ByteArray(16) { it.toByte() }
        assertFailsWith<IllegalStateException> {
            VaultPasswordProvisioning(VaultPasswordCredentials(provider)) { salt }.provision("password")
        }
        assertEquals(1, provider.calls); assertTrue(salt.all { it == 0.toByte() })
    }
}
