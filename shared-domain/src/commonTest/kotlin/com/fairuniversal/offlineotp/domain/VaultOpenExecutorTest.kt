package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class VaultOpenExecutorTest {
    private class Port : VaultOpenPort {
        var present = true
        var reads = 0
        var decryptions = 0
        var readError = false
        var decryptError: PersistenceReadFailure? = null
        var encrypted = ByteArray(28) { 7 }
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
}
