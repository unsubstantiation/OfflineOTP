package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class AutomaticBackupExecutorTest {
    private val executor = AutomaticBackupExecutor()
    private fun name(time: Long, extension: String = "aes") = executor.name(time, "00000000-0000-0000-0000-000000000000", extension)!!
    private class Admission : BackupWorkAdmission {
        var allowed = true
        override fun active() = allowed
    }
    private class Directory : ManagedBackupDirectory {
        val files = mutableMapOf<String, ByteArray>()
        val removed = mutableListOf<String>()
        var writes = 0; var failWrite = false; var failAfterWrite = false; var badRead = false; var failRead = false; var failRemove = false
        var onWrite: () -> Unit = {}; var onRead: () -> Unit = {}; var onRemove: () -> Unit = {}
        override fun regularNames() = files.keys.toList()
        override fun writeNew(name: String, bytes: ByteArray) {
            writes++; check(!failWrite && name !in files)
            files[name] = bytes.copyOf(); onWrite(); check(!failAfterWrite)
        }
        override fun read(name: String): ByteArray {
            check(!failRead); onRead()
            return if (badRead) byteArrayOf(0) else checkNotNull(files[name]).copyOf()
        }
        override fun removeRegular(name: String) {
            check(!failRemove); removed += name; files.remove(name); onRemove()
        }
    }
    private fun directory() = Directory().also { dir -> (1L..4L).forEach { dir.files[name(it)] = byteArrayOf(1) } }
    @Test fun verifiesExclusiveWriteBeforeScopedRetentionAndKeepsBorrowedBytes() {
        val dir = directory(); val bytes = byteArrayOf(8, 9)
        dir.files["manual.aes"] = byteArrayOf(7)
        dir.files[name(1, "offlineotp")] = byteArrayOf(6)
        assertTrue(executor.write(dir, Admission(), name(5), bytes, 2, "aes").saved)
        assertEquals(listOf(name(1), name(2), name(3)), dir.removed)
        assertContentEquals(byteArrayOf(8, 9), bytes)
        assertContentEquals(bytes, dir.files[name(5)])
        assertTrue("manual.aes" in dir.files); assertTrue(name(1, "offlineotp") in dir.files)
    }
    @Test fun failuresBeforeOrAfterWriteAndBadReadbackNeverAuthorizePruningOrCleanup() {
        for (mode in 0..3) {
            val dir = directory()
            dir.failWrite = mode == 0; dir.failAfterWrite = mode == 1; dir.badRead = mode == 2; dir.failRead = mode == 3
            assertFalse(executor.write(dir, Admission(), name(5), byteArrayOf(2), 1, "aes").saved)
            assertTrue(dir.removed.isEmpty()); assertTrue(name(1) in dir.files)
            if (mode != 0) assertTrue(name(5) in dir.files)
        }
    }
    @Test fun collisionDoesNotOverwriteOrPrune() {
        val dir = directory(); val original = dir.files[name(4)]!!.copyOf()
        assertEquals(BackupExecutionFailure.WRITE_FAILED, executor.write(dir, Admission(), name(4), byteArrayOf(9), 1, "aes").failure)
        assertContentEquals(original, dir.files[name(4)]); assertTrue(dir.removed.isEmpty())
    }
    @Test fun revocationBeforeWriteAfterWriteAfterReadAndBetweenRemovalsStopsEffects() {
        for (mode in 0..3) {
            val dir = directory(); val admission = Admission()
            when (mode) {
                0 -> admission.allowed = false
                1 -> dir.onWrite = { admission.allowed = false }
                2 -> dir.onRead = { admission.allowed = false }
                3 -> dir.onRemove = { admission.allowed = false }
            }
            assertEquals(BackupExecutionFailure.CANCELLED, executor.write(dir, admission, name(5), byteArrayOf(2), 1, "aes").failure)
            assertEquals(if (mode == 0) 0 else 1, dir.writes)
            assertEquals(if (mode == 3) 1 else 0, dir.removed.size)
        }
    }
    @Test fun clockRollbackNeverDeletesJustVerifiedOutputAndRetentionFailureKeepsIt() {
        val dir = directory()
        assertTrue(executor.write(dir, Admission(), name(0), byteArrayOf(5), 1, "aes").saved)
        assertTrue(name(0) in dir.files); assertTrue(name(4) in dir.files)
        val failed = directory().also { it.failRemove = true }
        assertEquals(BackupExecutionFailure.RETENTION_FAILED, executor.write(failed, Admission(), name(5), byteArrayOf(5), 1, "aes").failure)
        assertTrue(name(5) in failed.files)
    }
    @Test fun malformedOrOversizedProviderListingCannotAuthorizeDeletion() {
        val base = directory()
        for (names in listOf(listOf("../" + name(1), "manual.aes"), List(100_001) { name(1) })) {
            val port = object : ManagedBackupDirectory by base {
                override fun regularNames() = names
            }
            executor.prune(port, Admission(), 1, "aes")
            assertTrue(base.removed.isEmpty())
        }
    }
    @Test fun cancellationAfterLastDeletionStillReportsCancelled() {
        val dir = Directory().also { it.files[name(1)] = byteArrayOf(1); it.files[name(2)] = byteArrayOf(2) }
        val admission = Admission()
        dir.onRemove = { admission.allowed = false }
        assertEquals(BackupExecutionFailure.CANCELLED, executor.prune(dir, admission, 1, "aes").failure)
        assertEquals(listOf(name(1)), dir.removed)
        assertTrue(name(2) in dir.files)
    }
    @Test fun invalidNamesParametersAndSizesFailWithoutEffects() {
        assertNull(executor.name(-1, "bad", "aes")); assertNull(executor.name(Long.MAX_VALUE, "bad", "aes"))
        assertNull(executor.name(1, "../../bad", "aes")); assertNull(executor.name(1, "00000000-0000-0000-0000-000000000000", "txt"))
        for (invalid in listOf("../" + name(5), "manual.aes", name(5, "offlineotp"))) {
            val dir = directory()
            assertFalse(executor.write(dir, Admission(), invalid, byteArrayOf(1), 1, "aes").saved)
            assertEquals(0, dir.writes)
        }
        val dir = directory()
        assertFalse(executor.write(dir, Admission(), name(5), byteArrayOf(), 1, "aes").saved)
        assertFalse(executor.prune(dir, Admission(), 0, "aes").saved)
        assertEquals(0, dir.writes); assertTrue(dir.removed.isEmpty())
    }
}
