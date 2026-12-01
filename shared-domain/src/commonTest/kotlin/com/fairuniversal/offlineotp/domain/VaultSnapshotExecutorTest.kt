package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class VaultSnapshotExecutorTest {
    private class Port : VaultSnapshotPort {
        var source = checkNotNull(VaultProtocol().makeVaultHeader("argon2id", ByteArray(16), 32, 1, 1).header).bytes() + ByteArray(30)
        var plain = "[]".encodeToByteArray()
        var authenticationCalls = 0
        var authenticationFailure = false
        override fun read() = source
        override fun authenticate(ciphertext: ByteArray): ByteArray {
            authenticationCalls++
            assertSame(source, ciphertext)
            if (authenticationFailure) error("private path")
            return plain
        }
    }
    @Test fun transfersExactOriginalCiphertextAndClearsPlaintext() {
        val port = Port()
        val before = port.source.copyOf()
        val result = VaultSnapshotExecutor().snapshot(port)
        assertSame(port.source, result)
        assertContentEquals(before, result)
        assertTrue(port.plain.all { it == 0.toByte() })
        result.fill(0)
    }
    @Test fun invalidOrNonContainerDataNeverReachesAuthenticationAndIsCleared() {
        for (bytes in listOf(ByteArray(30) { 8 }, byteArrayOf(1), byteArrayOf())) {
            val port = Port().apply { source = bytes }
            assertFailsWith<IllegalStateException> { VaultSnapshotExecutor().snapshot(port) }
            assertEquals(0, port.authenticationCalls)
            assertTrue(bytes.all { it == 0.toByte() })
        }
    }
    @Test fun malformedAuthenticatedDocumentsCannotEscapeAndAllBuffersAreCleared() {
        for (text in listOf("{}", "[null]")) {
            val port = Port().apply { plain = text.encodeToByteArray() }
            assertFailsWith<IllegalStateException> { VaultSnapshotExecutor().snapshot(port) }
            assertTrue(port.source.all { it == 0.toByte() })
            assertTrue(port.plain.all { it == 0.toByte() })
        }
        val port = Port().apply { plain = byteArrayOf(0xff.toByte()) }
        assertFailsWith<IllegalStateException> { VaultSnapshotExecutor().snapshot(port) }
        assertTrue(port.plain.all { it == 0.toByte() })
    }
    @Test fun authenticationFailureIsRedactedAndClearsFailedCiphertext() {
        val port = Port().apply { authenticationFailure = true }
        val failure = assertFailsWith<IllegalStateException> { VaultSnapshotExecutor().snapshot(port) }
        assertFalse(failure.message.orEmpty().contains("private"))
        assertTrue(port.source.all { it == 0.toByte() })
    }
}
