package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class BackupCoordinationTest {
    private class Admission : BackupWorkAdmission {
        var allowed = true
        override fun active() = allowed
    }
    private class Directory : ManagedBackupDirectory {
        var writes = 0; var bytes = byteArrayOf()
        override fun regularNames() = emptyList<String>()
        override fun writeNew(name: String, bytes: ByteArray) { writes++; this.bytes = bytes.copyOf() }
        override fun read(name: String) = bytes.copyOf()
        override fun removeRegular(name: String) { error("No deletion expected") }
    }
    private val name = AutomaticBackupExecutor().name(1, "00000000-0000-0000-0000-000000000000", "aes")!!
    private fun write(port: BackupDirectoryCoordinator, admission: Admission = Admission()) =
        CoordinatedAutomaticBackup().write(port, admission, name, byteArrayOf(1), 2, "aes")
    @Test fun onlyOneSuccessfulSynchronousAccessorCanReportSuccess() {
        for (calls in 0..2) {
            val directory = Directory()
            val port = object : BackupDirectoryCoordinator {
                override fun coordinate(accessor: (ManagedBackupDirectory) -> Unit): Boolean {
                    repeat(calls) { accessor(directory) }; return true
                }
            }
            assertEquals(calls == 1, write(port))
            assertEquals(if (calls == 0) 0 else 1, directory.writes)
        }
    }
    @Test fun providerErrorsBeforeOrAfterAccessorNeverReportSuccessOrRetry() {
        for (after in listOf(false, true)) {
            val directory = Directory()
            val port = object : BackupDirectoryCoordinator {
                override fun coordinate(accessor: (ManagedBackupDirectory) -> Unit): Boolean {
                    if (after) accessor(directory)
                    return false
                }
            }
            assertFalse(write(port)); assertEquals(if (after) 1 else 0, directory.writes)
        }
    }
    @Test fun cancellationDuringCoordinationPreventsWriteAndAfterWritePreventsSuccess() {
        for (after in listOf(false, true)) {
            val admission = Admission(); val directory = Directory()
            val port = object : BackupDirectoryCoordinator {
                override fun coordinate(accessor: (ManagedBackupDirectory) -> Unit): Boolean {
                    if (!after) admission.allowed = false
                    accessor(directory); admission.allowed = false; return true
                }
            }
            assertFalse(write(port, admission)); assertEquals(if (after) 1 else 0, directory.writes)
        }
    }
    @Test fun exceptionsAndLateAccessorsFailClosed() {
        val directory = Directory()
        var retained: ((ManagedBackupDirectory) -> Unit)? = null
        val late = object : BackupDirectoryCoordinator {
            override fun coordinate(accessor: (ManagedBackupDirectory) -> Unit): Boolean { retained = accessor; return true }
        }
        assertFalse(write(late)); retained!!(directory); assertEquals(0, directory.writes)
        val throws = object : BackupDirectoryCoordinator {
            override fun coordinate(accessor: (ManagedBackupDirectory) -> Unit): Boolean { error("provider") }
        }
        assertFalse(write(throws))
    }
}
