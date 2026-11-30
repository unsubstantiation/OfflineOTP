package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class VerifiedAutomaticBackupDestinationTest {
    @Test fun successRequiresExactReadbackAndReleasesBothOwnedBuffers() {
        var active = true
        var reads = 0
        var writes = 0
        var released = 0
        val output = byteArrayOf(7, 8)
        val readback = output.copyOf()
        val admission = object : BackupWorkAdmission { override fun active() = active }
        val target = VerifiedAutomaticBackupDestination(object : AutomaticBackupDocument {
            override fun write(bytes: ByteArray, admission: BackupWorkAdmission): Boolean {
                writes++; assertContentEquals(output, bytes); return admission.active()
            }
            override fun readBack(): ByteArray { reads++; return readback }
        })
        assertTrue(AutomaticBackupWorker().execute(object : AutomaticBackupPayload {
            override fun materialize() = output
            override fun dispose() { released++ }
        }, target, admission))
        assertEquals(1, reads); assertEquals(1, writes); assertEquals(1, released)
        assertTrue(output.all { it == 0.toByte() }); assertTrue(readback.all { it == 0.toByte() })
        active = false
        assertFalse(target.write(byteArrayOf(1), admission)); assertEquals(1, writes)
    }

    @Test fun providerMismatchFailureOrRevocationNeverAuthorizesRetention() {
        for (mode in 0..6) {
            var active = mode != 4
            var reads = 0
            val stored = byteArrayOf(if (mode == 0) 9 else 1)
            val admission = object : BackupWorkAdmission { override fun active() = active }
            val target = VerifiedAutomaticBackupDestination(object : AutomaticBackupDocument {
                override fun write(bytes: ByteArray, admission: BackupWorkAdmission): Boolean {
                    if (mode == 1) active = false
                    if (mode == 6) error("Provider write failure")
                    return mode != 5
                }
                override fun readBack(): ByteArray {
                    reads++
                    if (mode == 2) error("Provider read failure")
                    if (mode == 3) active = false
                    return stored
                }
            })
            val output = byteArrayOf(1)
            assertFalse(AutomaticBackupWorker().execute(object : AutomaticBackupPayload {
                override fun materialize() = output
                override fun dispose() { output.fill(0) }
            }, target, admission))
            assertTrue(output.all { it == 0.toByte() })
            if (mode == 0 || mode == 3) assertTrue(stored.all { it == 0.toByte() })
            if (mode == 1 || mode >= 4) assertEquals(0, reads)
        }
    }
}
