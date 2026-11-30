package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class AutomaticBackupWorkerTest {
    private class Admission(var allowed: Boolean = true) : BackupWorkAdmission { override fun active() = allowed }
    private class Payload : AutomaticBackupPayload {
        val bytes = byteArrayOf(1, 2, 3)
        var calls = 0; var releases = 0; var fail = false
        var before: () -> Unit = {}
        override fun materialize(): ByteArray { calls++; before(); check(!fail); return bytes }
        override fun dispose() { releases++ }
    }
    @Test fun successfulDeliveryBorrowsCiphertextThenClearsAndReleases() {
        val payload = Payload(); val admission = Admission(); var calls = 0
        assertTrue(AutomaticBackupWorker().execute(payload, object : AutomaticBackupDestination {
            override fun write(encrypted: ByteArray, admission: BackupWorkAdmission): Boolean {
                calls++; assertSame(payload.bytes, encrypted); assertContentEquals(byteArrayOf(1, 2, 3), encrypted)
                assertTrue(admission.active()); return true
            }
        }, admission))
        assertEquals(1, calls); assertEquals(1, payload.releases)
        assertTrue(payload.bytes.all { it == 0.toByte() })
    }
    @Test fun revocationAtEveryBoundaryNeverPublishesSuccessAndAlwaysReleases() {
        for (stage in 0..2) {
            val payload = Payload(); val admission = Admission(stage != 0); var writes = 0
            if (stage == 1) payload.before = { admission.allowed = false }
            assertFalse(AutomaticBackupWorker().execute(payload, object : AutomaticBackupDestination {
                override fun write(encrypted: ByteArray, admission: BackupWorkAdmission): Boolean {
                    writes++; (admission as Admission).allowed = false; return true
                }
            }, admission))
            assertEquals(if (stage == 0) 0 else 1, payload.calls)
            assertEquals(if (stage == 2) 1 else 0, writes)
            assertEquals(1, payload.releases)
            if (stage != 0) assertTrue(payload.bytes.all { it == 0.toByte() })
        }
    }
    @Test fun materializeAndWriteExceptionsAndRefusalsFailClosedWithoutRetry() {
        for (stage in 0..2) {
            val payload = Payload().apply { fail = stage == 0 }; var writes = 0
            assertFalse(AutomaticBackupWorker().execute(payload, object : AutomaticBackupDestination {
                override fun write(encrypted: ByteArray, admission: BackupWorkAdmission): Boolean {
                    writes++; check(stage != 1); return false
                }
            }, Admission()))
            assertEquals(if (stage == 0) 0 else 1, writes)
            assertEquals(1, payload.calls); assertEquals(1, payload.releases)
            if (stage != 0) assertTrue(payload.bytes.all { it == 0.toByte() })
        }
    }
    @Test fun releaseFailureCannotReportSuccessAndEmptyPayloadCannotWrite() {
        for (empty in listOf(false, true)) {
            val bytes = if (empty) byteArrayOf() else byteArrayOf(1)
            var writes = 0; var releases = 0
            assertFalse(AutomaticBackupWorker().execute(object : AutomaticBackupPayload {
                override fun materialize() = bytes
                override fun dispose() { releases++; if (!empty) error("cleanup failure") }
            }, object : AutomaticBackupDestination {
                override fun write(encrypted: ByteArray, admission: BackupWorkAdmission): Boolean { writes++; return true }
            }, Admission()))
            assertEquals(if (empty) 0 else 1, writes); assertEquals(1, releases)
            assertTrue(bytes.all { it == 0.toByte() })
        }
    }
    @Test fun fullCopyIsDetachedOneUseAndNeverCallsExportEncryption() {
        val borrowed = byteArrayOf(4, 5, 6)
        val payload = AutomaticBackupSnapshotPayload("", "", borrowed, object : AutomaticBackupExportSealer {
            override fun seal(password: String, document: String): ByteArray = error("Must not encrypt full copy")
        })
        assertEquals("offlineotp", payload.fileExtension)
        val transferred = payload.materialize()
        assertNotSame(borrowed, transferred); assertContentEquals(borrowed, transferred)
        assertFails { payload.materialize() }
        payload.dispose(); assertFails { payload.materialize() }
        assertContentEquals(byteArrayOf(4, 5, 6), borrowed)
        transferred.fill(0)
    }
    @Test fun exportIsOneUseEvenWhenEncryptionFailsAndReleaseIsTerminal() {
        var calls = 0
        val payload = AutomaticBackupSnapshotPayload("[]", "secret", null, object : AutomaticBackupExportSealer {
            override fun seal(password: String, document: String): ByteArray {
                calls++; assertEquals("secret", password); assertEquals("[]", document); error("Failure")
            }
        })
        assertEquals("aes", payload.fileExtension)
        assertFails { payload.materialize() }; assertFails { payload.materialize() }
        payload.dispose(); payload.dispose(); assertFails { payload.materialize() }
        assertEquals(1, calls)
        assertEquals("AutomaticBackupSnapshotPayload(redacted)", payload.toString())
    }
}
