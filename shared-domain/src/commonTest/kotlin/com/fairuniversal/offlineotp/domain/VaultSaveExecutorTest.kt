package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class VaultSaveExecutorTest {
    private class Port : VaultSavePort {
        val events = mutableListOf<String>()
        val buffers = mutableListOf<ByteArray>()
        var failAt = ""
        var wrongDocument = false
        var corruptRead = false
        private fun step(name: String) { events.add(name); if (failAt == name) error("private data") }
        private fun owned(bytes: ByteArray) = bytes.also { buffers.add(it) }
        override fun seal(plaintext: ByteArray): ByteArray {
            step("seal"); buffers.add(plaintext); return owned(ByteArray(30) { 7 })
        }
        override fun open(candidate: ByteArray): ByteArray {
            step("open"); return owned((if (wrongDocument) "{}" else "[]").encodeToByteArray())
        }
        override fun writeAtomic(candidate: ByteArray) { step("write") }
        override fun read(): ByteArray { step("read"); return owned(ByteArray(30) { if (corruptRead) 8 else 7 }) }
    }
    @Test fun exactVerificationPrecedesWriteAndReadbackAndClearsEveryBuffer() {
        val port = Port()
        VaultSaveExecutor().save("[]", port)
        assertEquals(listOf("seal", "open", "write", "read"), port.events)
        assertTrue(port.buffers.all { bytes -> bytes.all { it == 0.toByte() } })
    }
    @Test fun validButDifferentAuthenticatedDocumentCannotAuthorizeWrite() {
        val port = Port().apply { wrongDocument = true }
        val failure = assertFailsWith<VaultSaveException> { VaultSaveExecutor().save("[]", port) }
        assertEquals(VaultSaveStage.VERIFYING, failure.stage)
        assertFalse("write" in port.events)
        assertTrue(port.buffers.all { bytes -> bytes.all { it == 0.toByte() } })
    }
    @Test fun providerFailureAtEveryBoundaryStopsLaterEffectsAndClearsOutputs() {
        for ((operation, stage) in listOf("seal" to VaultSaveStage.PREPARING, "open" to VaultSaveStage.VERIFYING,
            "write" to VaultSaveStage.PROMOTING, "read" to VaultSaveStage.READBACK)) {
            val port = Port().apply { failAt = operation }
            val failure = assertFailsWith<VaultSaveException> { VaultSaveExecutor().save("[]", port) }
            assertEquals(stage, failure.stage)
            assertEquals(operation, port.events.last())
            assertFalse(failure.message.orEmpty().contains("private"))
            assertTrue(port.buffers.all { bytes -> bytes.all { it == 0.toByte() } })
        }
    }
    @Test fun corruptReadbackCannotReportSuccessOrTriggerRollback() {
        val port = Port().apply { corruptRead = true }
        assertEquals(VaultSaveStage.READBACK,
            assertFailsWith<VaultSaveException> { VaultSaveExecutor().save("[]", port) }.stage)
        assertEquals(listOf("seal", "open", "write", "read"), port.events)
        assertTrue(port.buffers.all { bytes -> bytes.all { it == 0.toByte() } })
    }
    @Test fun ambiguousSaveQuarantinesEveryOwnerSharingAdmission() {
        val admission = VaultMutationAdmission()
        val port = Port().apply { failAt = "read" }
        assertFailsWith<VaultSaveException> { VaultSaveExecutor(admission).save("[]", port) }
        assertTrue(admission.blocked)
        val retry = Port()
        assertEquals(VaultSaveStage.RECOVERY_REQUIRED,
            assertFailsWith<VaultSaveException> { VaultSaveExecutor(admission).save("[]", retry) }.stage)
        assertTrue(retry.events.isEmpty())
        assertEquals("VaultMutationAdmission(redacted)", admission.toString())
    }
    @Test fun prePromotionFailureDoesNotQuarantineOrAuthorizeAnyWrite() {
        val admission = VaultMutationAdmission()
        val port = Port().apply { wrongDocument = true }
        assertFailsWith<VaultSaveException> { VaultSaveExecutor(admission).save("[]", port) }
        assertFalse(admission.blocked)
        assertFalse("write" in port.events)
        VaultSaveExecutor(admission).save("[]", Port())
    }
    @Test fun malformedDocumentDoesNotReachCryptoOrStorage() {
        for (document in listOf("{}", "[null]", "\uD800")) {
            val port = Port()
            assertEquals(VaultSaveStage.INPUT,
                assertFailsWith<VaultSaveException> { VaultSaveExecutor().save(document, port) }.stage)
            assertTrue(port.events.isEmpty())
        }
    }
}
