package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EncryptedBackupExportFlowTest {
    private class Authority : BackupExportAuthority {
        var epoch = 7L
        var allowed = true
        var duringCheck: () -> Unit = {}
        override fun generation() = epoch
        override fun authorized(): Boolean { duringCheck(); return allowed }
    }

    @Test fun reservesBeforeNativePreparationAndCompletesExactlyOnce() {
        val port = Authority(); val flow = EncryptedBackupExportFlow(7)
        assertFalse(flow.prepared(port))
        assertFalse(flow.complete(port, null))
        assertTrue(flow.begin(port))
        assertTrue(flow.busy)
        assertEquals(EncryptedBackupExportPhase.PREPARING, flow.phase)
        assertFalse(flow.begin(port))
        assertTrue(flow.prepared(port))
        assertFalse(flow.prepared(port))
        assertTrue(flow.complete(port, null))
        assertTrue(flow.succeeded)
        assertFalse(flow.busy)
        assertFalse(flow.complete(port, EncryptedBackupExportFailure.EXPORT))
        assertFalse(flow.begin(port))
    }

    @Test fun invalidPreparationAndFailedWritePermitExplicitFreshSubmissionOnly() {
        val port = Authority(); val flow = EncryptedBackupExportFlow(7)
        assertTrue(flow.begin(port))
        assertTrue(flow.preparationFailed(port, EncryptedBackupExportFailure.PASSWORD))
        assertEquals(EncryptedBackupExportFailure.PASSWORD, flow.failure)
        assertFalse(flow.prepared(port))
        assertTrue(flow.begin(port))
        assertEquals(null, flow.failure)
        assertTrue(flow.prepared(port))
        assertTrue(flow.complete(port, EncryptedBackupExportFailure.EXISTS))
        assertEquals(EncryptedBackupExportFailure.EXISTS, flow.failure)
        assertFalse(flow.succeeded)
        assertTrue(flow.begin(port))
    }

    @Test fun staleOrClosedOwnerCannotAdvanceOrAnnounceAnEffect() {
        for (duringPreparation in listOf(true, false)) for (reason in 0..2) {
            val port = Authority(); val flow = EncryptedBackupExportFlow(7)
            assertTrue(flow.begin(port))
            if (!duringPreparation) assertTrue(flow.prepared(port))
            when (reason) { 0 -> flow.close(); 1 -> port.epoch++; else -> port.allowed = false }
            if (duringPreparation) assertFalse(flow.prepared(port)) else assertFalse(flow.complete(port, null))
            assertFalse(flow.succeeded)
            assertFalse(flow.busy)
            assertEquals(EncryptedBackupExportPhase.CLOSED, flow.phase)
        }
    }

    @Test fun reentrantAuthorityCannotSubmitOrResurrectAClosedFlow() {
        val port = Authority(); val flow = EncryptedBackupExportFlow(7)
        port.duringCheck = {
            assertFalse(flow.begin(port))
            assertFalse(flow.prepared(port))
            assertFalse(flow.complete(port, null))
            flow.close()
        }
        assertFalse(flow.begin(port))
        assertEquals(EncryptedBackupExportPhase.CLOSED, flow.phase)
    }
}
