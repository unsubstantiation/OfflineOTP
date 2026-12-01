package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class VaultByteCopyTest {
    private class Port : VaultByteCopyPort {
        val events = mutableListOf<String>()
        val temporary = mutableListOf<ByteArray>()
        var stored = ByteArray(30) { 4 }
        var source = ByteArray(30) { 7 }
        var failAt = ""
        var corrupt = false
        private fun step(name: String) { events.add(name); if (failAt == name) error("private path") }
        override fun readSource(): ByteArray { step("source"); return source.copyOf().also { temporary.add(it) } }
        override fun writeDestination(bytes: ByteArray) { step("write"); stored = bytes.copyOf() }
        override fun readDestination(): ByteArray {
            step("readback")
            return (if (corrupt) byteArrayOf(1) else stored.copyOf()).also { temporary.add(it) }
        }
    }
    @Test fun exactCopyVerifiesAndClearsOwnedBuffersNotPersistentStorage() {
        val port = Port(); val admission = VaultMutationAdmission()
        assertTrue(VaultByteCopy(admission).copy(port))
        assertEquals(listOf("source", "write", "readback"), port.events)
        assertContentEquals(port.source, port.stored)
        assertTrue(port.stored.all { it == 7.toByte() })
        assertTrue(port.temporary.all { bytes -> bytes.all { it == 0.toByte() } })
        assertFalse(admission.blocked)
    }
    @Test fun readFailureAndInvalidInputDoNotMutateOrQuarantine() {
        for (badRead in listOf(false, true)) {
            val port = Port().apply { if (badRead) failAt = "source" else source = byteArrayOf(7) }
            val admission = VaultMutationAdmission()
            assertFalse(VaultByteCopy(admission).copy(port))
            assertEquals(listOf("source"), port.events)
            assertFalse(admission.blocked)
            assertTrue(port.stored.all { it == 4.toByte() })
            assertTrue(port.temporary.all { bytes -> bytes.all { it == 0.toByte() } })
        }
    }
    @Test fun uncertainDestinationFailuresBlockAllFurtherCopyEffects() {
        for (stage in listOf("write", "readback", "corrupt")) {
            val port = Port().apply { if (stage == "corrupt") corrupt = true else failAt = stage }
            val admission = VaultMutationAdmission()
            assertFalse(VaultByteCopy(admission).copy(port))
            assertTrue(admission.blocked)
            assertTrue(port.temporary.all { bytes -> bytes.all { it == 0.toByte() } })
            val retry = Port()
            assertFalse(VaultByteCopy(admission).copy(retry))
            assertTrue(retry.events.isEmpty())
            assertEquals(1, port.events.count { it == "write" })
        }
    }
    @Test fun recoveryAuthenticatesBeforeWriteAndClearsBothReturnedBuffers() {
        for (document in listOf("[]", "{}", "[null]", "\uD800")) {
            val admission = VaultMutationAdmission()
            val encrypted = ByteArray(30) { 7 }
            val plain = document.encodeToByteArray()
            var writes = 0
            var stored = byteArrayOf()
            val port = object : VaultRecoveryPort {
                override fun readSource() = encrypted
                override fun authenticate(ciphertext: ByteArray): ByteArray {
                    assertEquals(0, writes)
                    assertTrue(ciphertext.all { it == 7.toByte() })
                    return plain
                }
                override fun writeDestination(bytes: ByteArray) { writes++; stored = bytes.copyOf() }
                override fun readDestination() = stored.copyOf()
            }
            assertEquals(document == "[]", VaultAuthenticatedRestore(admission).restore(port))
            assertEquals(if (document == "[]") 1 else 0, writes)
            assertTrue(encrypted.all { it == 0.toByte() })
            assertTrue(plain.all { it == 0.toByte() })
            assertFalse(admission.blocked)
        }
    }
    @Test fun failedAuthenticationDoesNotWriteAndQuarantineDoesNotEvenRead() {
        val admission = VaultMutationAdmission()
        val encrypted = ByteArray(30) { 7 }
        var reads = 0
        val port = object : VaultRecoveryPort {
            override fun readSource(): ByteArray { reads++; return encrypted }
            override fun authenticate(ciphertext: ByteArray): ByteArray = error("wrong key")
            override fun writeDestination(bytes: ByteArray) = error("must not write")
            override fun readDestination(): ByteArray = error("must not read")
        }
        assertFalse(VaultAuthenticatedRestore(admission).restore(port))
        assertEquals(1, reads)
        assertTrue(encrypted.all { it == 0.toByte() })
        assertFalse(admission.blocked)
        admission.quarantine()
        assertFalse(VaultAuthenticatedRestore(admission).restore(port))
        assertEquals(1, reads)
    }

}
