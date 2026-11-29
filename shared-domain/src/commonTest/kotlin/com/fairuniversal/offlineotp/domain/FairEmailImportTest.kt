package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class FairEmailImportTest {
    private class Probe : FairEmailTransport {
        val borrowed = mutableListOf<ByteArray>()
        var key = ByteArray(32) { 7 }
        var opened = FairEmailVectors.bytes(FairEmailVectors.plain)
        var expanded = FairEmailVectors.bytes(FairEmailVectors.plain)
        var failDerive = false
        var failDecrypt = false
        var failInflate = false
        var versionSeen = -1
        override fun derive(password: ByteArray, salt: ByteArray, version: Int): ByteArray {
            borrowed.add(password); borrowed.add(salt); versionSeen = version
            assertEquals(FairEmailVectors.password, password.decodeToString())
            if (failDerive) throw IllegalArgumentException("derive SECRET")
            return key
        }
        override fun decrypt(key: ByteArray, iv: ByteArray, ciphertext: ByteArray, version: Int): ByteArray {
            borrowed.add(iv); borrowed.add(ciphertext)
            if (failDecrypt) throw IllegalArgumentException("SECRET error must not escape")
            return opened
        }
        override fun gunzip(input: ByteArray, limit: Int): ByteArray {
            assertEquals(8 * 1024 * 1024, limit)
            if (failInflate) throw FairEmailTransportFailure("TOO_LARGE")
            return expanded
        }
        fun assertCleared() { assertTrue(key.all { it == 0.toByte() }); borrowed.forEach { assertTrue(it.all { b -> b == 0.toByte() }) } }
    }
    @Test fun formatRecognitionAndPlainImportsDoNotNeedAProviderOrPassword() {
        val probe = Probe()
        val plain = FairEmailVectors.bytes(FairEmailVectors.plain); val original = plain.copyOf()
        assertFalse(FairEmailImport.needsPassword(plain))
        assertFalse(FairEmailImport.needsPassword(FairEmailVectors.bytes(FairEmailVectors.gzip)))
        assertTrue(FairEmailImport.needsPassword(FairEmailVectors.bytes(FairEmailVectors.v1Gzip)))
        assertFalse(FairEmailImport.needsPassword(byteArrayOf()))
        assertNull(FairEmailImport(probe).importFile(plain, null, 9007199254740993).error)
        assertContentEquals(original, plain); assertEquals(-1, probe.versionSeen)
        val zipped = FairEmailVectors.bytes(FairEmailVectors.gzip)
        assertNull(FairEmailImport(probe).importFile(zipped, null, 0).error)
        assertTrue(probe.expanded.all { it == 0.toByte() })
    }
    @Test fun bothEncryptedVersionsUseOneSelectedProviderAndClearAllOwnedBuffers() {
        for ((version, fixture) in listOf(0 to FairEmailVectors.v0Plain, 1 to FairEmailVectors.v1Plain)) {
            val probe = Probe(); val input = FairEmailVectors.bytes(fixture); val original = input.copyOf()
            val result = FairEmailImport(probe).importFile(input, FairEmailVectors.password, 9007199254740993)
            assertNull(result.error); assertNotNull(result.json); assertEquals(version, probe.versionSeen)
            probe.assertCleared(); assertTrue(probe.opened.all { it == 0.toByte() }); assertContentEquals(original, input)
        }
        val probe = Probe(); probe.opened = FairEmailVectors.bytes(FairEmailVectors.gzip)
        assertNull(FairEmailImport(probe).importFile(FairEmailVectors.bytes(FairEmailVectors.v1Gzip), FairEmailVectors.password, 0).error)
        probe.assertCleared(); assertTrue(probe.opened.all { it == 0.toByte() }); assertTrue(probe.expanded.all { it == 0.toByte() })
    }
    @Test fun providerFailuresDoNotFallbackLeakOrPublishPartialDocuments() {
        val probe = Probe(); probe.failDecrypt = true
        val result = FairEmailImport(probe).importFile(FairEmailVectors.bytes(FairEmailVectors.v1Plain), FairEmailVectors.password, 0)
        assertEquals("DECRYPTION_FAILED", result.error); assertNull(result.json); probe.assertCleared()
        assertEquals("FairEmailImportReply(redacted)", result.toString())
        val bomb = Probe(); bomb.failInflate = true
        assertEquals("TOO_LARGE", FairEmailImport(bomb).importFile(FairEmailVectors.bytes(FairEmailVectors.gzip), null, 0).error)
        val invalid = Probe(); invalid.opened = "{broken}".encodeToByteArray()
        assertEquals("INVALID_BACKUP", FairEmailImport(invalid).importFile(FairEmailVectors.bytes(FairEmailVectors.v0Plain), FairEmailVectors.password, 0).error)
        invalid.assertCleared(); assertTrue(invalid.opened.all { it == 0.toByte() })
    }
    @Test fun failedDerivationInflationAndOversizedOutputsReleaseTransportInputs() {
        val derive = Probe(); derive.failDerive = true
        val encrypted = FairEmailVectors.bytes(FairEmailVectors.v1Gzip)
        assertEquals("DECRYPTION_FAILED", FairEmailImport(derive).importFile(encrypted, FairEmailVectors.password, 0).error)
        derive.borrowed.forEach { assertTrue(it.all { b -> b == 0.toByte() }) }
        val inflated = Probe(); inflated.opened = FairEmailVectors.bytes(FairEmailVectors.gzip); inflated.failInflate = true
        assertEquals("TOO_LARGE", FairEmailImport(inflated).importFile(encrypted, FairEmailVectors.password, 0).error)
        inflated.assertCleared(); assertTrue(inflated.opened.all { it == 0.toByte() })
        val oversized = Probe(); oversized.opened = ByteArray(FairEmailImport.MAX_BYTES + 1) { 7 }
        assertEquals("TOO_LARGE", FairEmailImport(oversized).importFile(encrypted, FairEmailVectors.password, 0).error)
        oversized.assertCleared(); assertTrue(oversized.opened.all { it == 0.toByte() })
        val bomb = Probe(); bomb.expanded = ByteArray(FairEmailImport.MAX_BYTES + 1) { 7 }
        assertEquals("TOO_LARGE", FairEmailImport(bomb).importFile(FairEmailVectors.bytes(FairEmailVectors.gzip), null, 0).error)
        assertTrue(bomb.expanded.all { it == 0.toByte() })
    }
    @Test fun missingPasswordUnknownVersionAndMalformedFramesAreRefusedBeforeCrypto() {
        val probe = Probe(); val importer = FairEmailImport(probe)
        val encrypted = FairEmailVectors.bytes(FairEmailVectors.v1Plain)
        assertEquals("PASSWORD_REQUIRED", importer.importFile(encrypted, null, 0).error)
        assertEquals("PASSWORD_REQUIRED", importer.importFile(encrypted, "", 0).error)
        val unsupported = encrypted.copyOf(); unsupported[15] = 2
        assertEquals("INVALID_BACKUP", importer.importFile(unsupported, "password", 0).error)
        for (input in listOf(encrypted.copyOf(20), ByteArray(47), ByteArray(49))) {
            assertEquals("INVALID_BACKUP", importer.importFile(input, "password", 0).error)
        }
        assertEquals(-1, probe.versionSeen)
        assertEquals("TOO_LARGE", importer.importFile(byteArrayOf(), null, 0).error)
        assertEquals("TOO_LARGE", importer.importFile(ByteArray(8 * 1024 * 1024 + 1), null, 0).error)
    }
}
