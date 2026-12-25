package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class VaultOpenExecutorTest {
    private class Port : VaultOpenPort {
        var present = true
        var reads = 0
        var decryptions = 0
        var readError = false
        var decryptError: PersistenceReadFailure? = null
        var encrypted = ByteArray(VaultProtocol.OVERHEAD_BYTES + 2) { 7 }
        var plain = "[]".encodeToByteArray()
        override fun exists() = PersistenceFlag(present)
        override fun read(): ByteArray {
            reads++
            if (readError) throw VaultOpenException(PersistenceReadFailure.IO_FAILURE)
            return encrypted
        }
        override fun decrypt(ciphertext: ByteArray): ByteArray {
            decryptions++
            assertTrue(ciphertext.all { it == 7.toByte() })
            decryptError?.let { throw VaultOpenException(it) }
            return plain
        }
    }
    @Test fun authenticatesAndValidatesBeforeReturningAndClearsBuffers() {
        val port = Port()
        val result = VaultOpenExecutor().open(port)
        assertEquals("[]", result.document)
        assertNull(result.failure)
        assertEquals(1, port.reads)
        assertEquals(1, port.decryptions)
        assertTrue(port.encrypted.all { it == 0.toByte() })
        assertTrue(port.plain.all { it == 0.toByte() })
        assertEquals("VaultOpenResult(redacted)", result.toString())
    }
    @Test fun missingAndReadFailureNeverDecrypt() {
        val missing = Port().apply { present = false }
        assertEquals(PersistenceReadFailure.MISSING, VaultOpenExecutor().open(missing).failure)
        assertEquals(0, missing.reads)
        val unreadable = Port().apply { readError = true }
        assertEquals(PersistenceReadFailure.IO_FAILURE, VaultOpenExecutor().open(unreadable).failure)
        assertEquals(0, unreadable.decryptions)
    }
    @Test fun authenticationFailureCannotExposeDocumentAndClearsCiphertext() {
        val port = Port().apply { decryptError = PersistenceReadFailure.AUTHENTICATION_FAILED }
        val result = VaultOpenExecutor().open(port)
        assertEquals(PersistenceReadFailure.AUTHENTICATION_FAILED, result.failure)
        assertNull(result.document)
        assertTrue(port.encrypted.all { it == 0.toByte() })
    }
    @Test fun malformedAndNonUtf8DocumentsFailClosedAndClearPlaintext() {
        for (bytes in listOf("{}".encodeToByteArray(), "[{},null]".encodeToByteArray(), byteArrayOf(0xff.toByte()))) {
            val port = Port().apply { plain = bytes }
            val result = VaultOpenExecutor().open(port)
            assertEquals(PersistenceReadFailure.CORRUPT, result.failure)
            assertNull(result.document)
            assertTrue(bytes.all { it == 0.toByte() })
        }
    }
    @Test fun invalidCiphertextSizeNeverReachesCrypto() {
        val port = Port().apply { encrypted = byteArrayOf(7) }
        assertEquals(PersistenceReadFailure.CORRUPT, VaultOpenExecutor().open(port).failure)
        assertEquals(0, port.decryptions)
        assertEquals(0, port.encrypted[0].toInt())
    }
    @Test fun unexpectedProviderExceptionIsRedactedAndCannotSucceed() {
        val port = object : VaultOpenPort {
            override fun exists(): PersistenceFlag = throw IllegalStateException("private path")
            override fun read() = error("unreachable")
            override fun decrypt(ciphertext: ByteArray) = error("unreachable")
        }
        val result = VaultOpenExecutor().open(port)
        assertEquals(PersistenceReadFailure.CORRUPT, result.failure)
        assertNull(result.document)
        assertFalse(result.toString().contains("private"))
    }
    @Test fun opaqueKeyOpeningOwnsRoutingValidationAndBufferLifetime() {
        val header = assertNotNull(VaultProtocol().makeVaultHeader(ByteArray(16), 32, 1, 1).header).bytes()
        val borrowed = header + ByteArray(30) { 7 }
        val before = borrowed.copyOf()
        var present = true; var reads = 0; var failRead = false
        val store = object : PersistenceByteStore {
            override fun exists() = PersistenceFlag(present)
            override fun read(): ByteArray { reads++; check(!failRead); return borrowed.copyOf() }
            override fun writeAtomic(bytes: ByteArray) { error("Read-only operation") }
        }
        var calls = 0; var sizeQueries = 0; var plaintext = "[]".encodeToByteArray()
        val temporaries = mutableListOf<ByteArray>()
        val key = object : VaultKeyDecryption {
            override fun portableKeySize(): Int { sizeQueries++; return 32 }
            override fun open(nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray {
                calls++; assertEquals(12, nonce.size); assertEquals(18, ciphertext.size); assertContentEquals(header, aad)
                temporaries.addAll(listOf(nonce, ciphertext, aad))
                return plaintext.copyOf().also { temporaries.add(it) }
            }
        }
        val executor = VaultOpenExecutor()
        present = false
        assertEquals(PersistenceReadFailure.MISSING, executor.openWithKey(store, null).failure)
        present = true
        assertEquals(PersistenceReadFailure.MISSING_KEY, executor.openWithKey(store, null).failure)
        assertEquals(0, reads)
        assertEquals("[]", executor.openWithKey(store, key).document)
        assertEquals(1, sizeQueries); assertEquals(1, calls)
        assertTrue(temporaries.all { bytes -> bytes.all { it == 0.toByte() } })
        assertContentEquals(before, borrowed)
        plaintext = byteArrayOf(0xc3.toByte(), 0x28)
        assertEquals(PersistenceReadFailure.CORRUPT, executor.openWithKey(store, key).failure)
        failRead = true
        assertEquals(PersistenceReadFailure.IO_FAILURE, executor.openWithKey(store, key).failure)
    }

    @Test fun onlyAContainerWithAMatchingKeySizeReachesDecryption() {
        val header = assertNotNull(VaultProtocol().makeVaultHeader(ByteArray(16), 32, 1, 1).header).bytes()
        var bytes = header + ByteArray(30)
        var calls = 0; var size = 32
        val store = object : PersistenceByteStore {
            override fun exists() = PersistenceFlag(true)
            override fun read() = bytes.copyOf()
            override fun writeAtomic(bytes: ByteArray) { error("No write") }
        }
        val key = object : VaultKeyDecryption {
            override fun portableKeySize() = size
            override fun open(nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray): ByteArray {
                calls++; assertContentEquals(header, aad); return "[]".encodeToByteArray()
            }
        }
        val executor = VaultOpenExecutor()
        assertEquals("[]", executor.openWithKey(store, key).document)
        size = 16
        assertEquals(PersistenceReadFailure.AUTHENTICATION_FAILED, executor.openWithKey(store, key).failure)
        size = 32; bytes[8] = 127 // An unsupported version is refused, never decrypted some other way.
        assertEquals(PersistenceReadFailure.CORRUPT, executor.openWithKey(store, key).failure)
        bytes = ByteArray(70) { 7 }
        assertEquals(PersistenceReadFailure.CORRUPT, executor.openWithKey(store, key).failure)
        assertEquals(1, calls)
    }

}
