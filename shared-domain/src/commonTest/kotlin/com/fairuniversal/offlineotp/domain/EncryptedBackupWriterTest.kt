package com.fairuniversal.offlineotp.domain

import kotlin.test.*

/** Ownership/wire-policy probes, not cryptographic vector tests. */
class EncryptedBackupWriterTest {
    private class Crypto : BackupEncryption {
        val owned = mutableListOf<ByteArray>()
        var fail = ""; var randomCalls = 0; var derived = 0
        var borrowedPlain: ByteArray? = null
        override fun random(count: Int): ByteArray {
            randomCalls++; check(fail != "random$randomCalls")
            return ByteArray(if (fail == "shortRandom") count - 1 else count) { 3 }.also { owned.add(it) }
        }
        override fun derive(password: String, salt: ByteArray, memoryKiB: Int, iterations: Int, parallelism: Int): ByteArray {
            derived++; assertEquals("secret", password); assertEquals(16, salt.size)
            assertEquals(65536, memoryKiB); assertEquals(3, iterations); assertEquals(4, parallelism)
            check(fail != "derive")
            return ByteArray(if (fail == "shortKey") 31 else 32) { 7 }.also { owned.add(it) }
        }
        override fun seal(plain: ByteArray, key: ByteArray, nonce: ByteArray): ByteArray {
            borrowedPlain = plain; check(fail != "seal")
            return (nonce + ByteArray(plain.size + if (fail == "shortCipher") 15 else 16) { 9 }).also { owned.add(it) }
        }
    }
    @Test fun checkedResultOwnsOutputAndPreservesFailureCategoriesWithoutFallback() {
        val crypto = Crypto()
        val result = EncryptedBackupWriter(crypto).sealResult("secret", "[]")
        assertNull(result.failure)
        val bytes = assertNotNull(result.bytes()); bytes.fill(0)
        assertEquals(60, assertNotNull(result.bytes()).size)
        assertEquals(79, assertNotNull(result.bytes())[0].toInt())
        result.destroy(); result.destroy(); assertNull(result.bytes())
        assertTrue(crypto.owned.all { owned -> owned.all { it == 0.toByte() } })
        val invalid = Crypto(); val writer = EncryptedBackupWriter(invalid)
        assertEquals(BackupWriteFailure.PASSWORD, writer.sealResult("", "[]").failure)
        assertEquals(BackupWriteFailure.PASSWORD, writer.sealResult("\uD800", "[]").failure)
        assertEquals(BackupWriteFailure.SIZE, writer.sealResult("secret", "x".repeat(VaultProtocol.MAX_DOCUMENT_BYTES)).failure)
        assertEquals(0, invalid.randomCalls)
        for (failure in listOf("random1", "random2", "derive", "seal", "shortCipher")) {
            val failed = EncryptedBackupWriter(Crypto().apply { fail = failure }).sealResult("secret", "[]")
            assertEquals(BackupWriteFailure.CRYPTO, failed.failure); assertNull(failed.bytes())
        }
    }
    @Test fun framingAndParametersMatchCurrentExportProtocolAndOwnedBuffersAreCleared() {
        val crypto = Crypto()
        val result = EncryptedBackupWriter(crypto).seal("secret", "日本語")
        val header = assertNotNull(VaultProtocol().backupHeader(result, result.size).header)
        assertEquals(ProtocolKdf.ARGON2ID, header.kdf)
        assertEquals(65536, header.memoryKiB); assertEquals(3, header.iterations); assertEquals(4, header.parallelism)
        assertEquals(58 + "日本語".encodeToByteArray().size, result.size)
        assertTrue(result.takeLast(16).all { it == 9.toByte() })
        assertTrue(crypto.owned.all { bytes -> bytes.all { it == 0.toByte() } })
        assertTrue(assertNotNull(crypto.borrowedPlain).all { it == 0.toByte() })
    }
    @Test fun entropyDerivationAndEncryptionFailuresNeverFallBackAndClearAcquiredBuffers() {
        for (failure in listOf("random1", "random2", "shortRandom", "derive", "shortKey", "seal", "shortCipher")) {
            val crypto = Crypto().apply { fail = failure }
            assertFails { EncryptedBackupWriter(crypto).seal("secret", "[]") }
            assertTrue(crypto.owned.all { bytes -> bytes.all { it == 0.toByte() } }, failure)
            crypto.borrowedPlain?.let { assertTrue(it.all { byte -> byte == 0.toByte() }) }
            assertTrue(crypto.derived <= 1)
        }
    }
    @Test fun invalidPasswordsAndMalformedUtf16FailBeforeAnyCrypto() {
        for ((password, document) in listOf("" to "[]", "s".repeat(1025) to "[]", "secret" to "\uD800", "\uD800" to "[]")) {
            val crypto = Crypto()
            assertFails { EncryptedBackupWriter(crypto).seal(password, document) }
            assertEquals(0, crypto.randomCalls)
        }
    }
}
