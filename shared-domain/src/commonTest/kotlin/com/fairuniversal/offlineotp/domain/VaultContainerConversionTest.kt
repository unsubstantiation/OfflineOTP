package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class VaultContainerConversionTest {
    private class Port : VaultContainerConversionPort {
        val events = mutableListOf<String>()
        val temporary = mutableListOf<ByteArray>()
        private fun owned(bytes: ByteArray) = bytes.also { temporary.add(it) }
        var source = ByteArray(30) { 1 }
        var candidate = ByteArray(40) { 2 }
        var backup = byteArrayOf()
        var corruptBackup = false
        var corruptPromotion = false
        var promoted = false
        var alreadyContainer = false
        override fun read(): ByteArray { events.add("read"); return owned(source.copyOf()) }
        override fun prepare(source: ByteArray): ByteArray? {
            events.add("prepare"); return if (alreadyContainer) null else owned(candidate.copyOf())
        }
        override fun writeBackup(source: ByteArray) { events.add("backup"); backup = source.copyOf() }
        override fun readBackup(): ByteArray {
            events.add("readBackup"); return owned(if (corruptBackup) byteArrayOf(9) else backup.copyOf())
        }
        override fun promote(candidate: ByteArray) {
            events.add("promote"); promoted = true
            source = if (corruptPromotion) byteArrayOf(9) else candidate.copyOf()
        }
    }
    @Test fun verifiesBothCopiesAndDoesNotChangeBorrowedPersistentBuffers() {
        val port = Port()
        assertNull(VaultContainerConversion(VaultMutationAdmission()).convert(port) { true })
        assertEquals(listOf("read", "prepare", "backup", "readBackup", "promote", "read"), port.events)
        assertTrue(port.temporary.all { bytes -> bytes.all { it == 0.toByte() } })
        assertTrue(port.source.all { it == 2.toByte() })
        assertTrue(port.backup.all { it == 1.toByte() })
    }
    @Test fun cancellationAfterBackupPreservesItWithoutPromotingOrQuarantining() {
        val admission = VaultMutationAdmission(); val port = Port(); var checks = 0
        assertEquals(PersistenceWriteFailure.CANCELED,
            VaultContainerConversion(admission).convert(port) { ++checks < 3 })
        assertFalse("promote" in port.events)
        assertTrue(port.backup.all { it == 1.toByte() })
        assertFalse(admission.blocked)
    }
    @Test fun corruptBackupQuarantinesWithoutPromoting() {
        val admission = VaultMutationAdmission(); val port = Port().apply { corruptBackup = true }
        assertEquals(PersistenceWriteFailure.BACKUP_FAILED, VaultContainerConversion(admission).convert(port) { true })
        assertTrue(admission.blocked)
        assertTrue(port.temporary.all { bytes -> bytes.all { it == 0.toByte() } })
        assertFalse("promote" in port.events)
        val retry = Port()
        assertEquals(PersistenceWriteFailure.IO_FAILURE, VaultContainerConversion(admission).convert(retry) { true })
        assertTrue(retry.events.isEmpty())
    }
    @Test fun corruptPromotionIsNotRolledBackAndPreservesBackup() {
        val admission = VaultMutationAdmission(); val port = Port().apply { corruptPromotion = true }
        assertEquals(PersistenceWriteFailure.IO_FAILURE, VaultContainerConversion(admission).convert(port) { true })
        assertTrue(admission.blocked)
        assertContentEquals(byteArrayOf(9), port.source)
        assertTrue(port.backup.all { it == 1.toByte() })
        assertEquals(1, port.events.count { it == "promote" })
    }
    @Test fun authenticatedContainerIsANoOpAndInitialCancellationDoesNotRead() {
        val port = Port().apply { alreadyContainer = true }
        assertNull(VaultContainerConversion(VaultMutationAdmission()).convert(port) { true })
        assertEquals(listOf("read", "prepare"), port.events)
        val cancelled = Port()
        assertEquals(PersistenceWriteFailure.CANCELED, VaultContainerConversion(VaultMutationAdmission()).convert(cancelled) { false })
        assertTrue(cancelled.events.isEmpty())
    }
}
