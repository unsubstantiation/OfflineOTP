package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class AutomaticBackupRuntimeTest {
    @Test fun configurationRejectionPreservesExistingSessionAndItsWork() {
        val runtime = AutomaticBackupRuntime()
        runtime.enable(7, 15)
        val ticket = runtime.begin(7, true).ticket
        runtime.configurationRejected(false)
        assertTrue(runtime.enabled); assertTrue(runtime.busy); assertFalse(runtime.failed)
        assertTrue(runtime.message.contains("existing writable private folder"))
        runtime.configurationRejected(true)
        assertTrue(runtime.message.contains("Migrate the legacy vault"))
        assertEquals(AutomaticBackupEffectKind.SCHEDULE, runtime.complete(ticket, 7, true, true).kind)
    }
    @Test fun snapshotAuthorityIsBoundToTicketGenerationAndReadiness() {
        val runtime = AutomaticBackupRuntime()
        runtime.enable(7, 15)
        val old = runtime.begin(7, true).ticket
        assertTrue(runtime.acceptsSnapshot(old, 7, true))
        assertFalse(runtime.acceptsSnapshot(old, 8, true))
        assertFalse(runtime.acceptsSnapshot(old, 7, false))
        assertFalse(runtime.acceptsSnapshot(old + 1, 7, true))
        runtime.disable(); runtime.enable(7, 15)
        val fresh = runtime.begin(7, true).ticket
        assertFalse(runtime.acceptsSnapshot(old, 7, true))
        assertTrue(runtime.acceptsSnapshot(fresh, 7, true))
        runtime.complete(old, 7, true, false)
        assertTrue(runtime.acceptsSnapshot(fresh, 7, true))
        runtime.complete(fresh, 7, true, true)
        assertFalse(runtime.acceptsSnapshot(fresh, 7, true))
    }
    @Test fun coalescesChangesAndSchedulesOneCatchUpThenPeriodicWork() {
        val runtime = AutomaticBackupRuntime()
        assertTrue(runtime.enable(7, 15))
        assertEquals(1000, runtime.changed(7, true).delayMillis)
        assertEquals(AutomaticBackupEffectKind.NONE, runtime.changed(7, true).kind)
        val work = runtime.begin(7, true)
        assertEquals(AutomaticBackupEffectKind.START, work.kind)
        assertTrue(runtime.busy)
        assertFalse(runtime.enable(8, 1))
        assertEquals(AutomaticBackupEffectKind.NONE, runtime.begin(7, true).kind)
        assertEquals(AutomaticBackupEffectKind.NONE, runtime.changed(7, true).kind)
        val catchUp = runtime.complete(work.ticket, 7, true, true)
        assertEquals(1000, catchUp.delayMillis)
        assertTrue(runtime.message.contains("New changes pending"))
        val next = runtime.begin(7, true)
        assertEquals(900000, runtime.complete(next.ticket, 7, true, true).delayMillis)
        assertTrue(runtime.message.contains("15 minutes"))
        assertFalse(runtime.busy)
    }
    @Test fun failuresStopWorkAndKeepVisibleFailureUntilDismissedOrReenabled() {
        val runtime = AutomaticBackupRuntime()
        runtime.enable(7, 1)
        val work = runtime.begin(7, true)
        assertEquals(AutomaticBackupEffectKind.STOP, runtime.complete(work.ticket, 7, true, false).kind)
        assertTrue(runtime.failed)
        assertFalse(runtime.enabled)
        assertTrue(runtime.message.contains("Existing backups were kept"))
        val message = runtime.message
        runtime.changed(7, true)
        assertEquals(message, runtime.message)
        runtime.dismissNotice()
        assertFalse(runtime.failed)
        assertEquals(AutomaticBackupEffectKind.STOP, runtime.restoreFailed().kind)
        assertTrue(runtime.failed)
        assertTrue(runtime.message.contains("forget the saved configuration"))
        assertTrue(runtime.enable(8, 1440))
        assertFalse(runtime.failed)
    }
    @Test fun staleGenerationAndRevokedAdmissionStopWithoutReportingStorageFailure() {
        for (mode in 0..1) {
            val runtime = AutomaticBackupRuntime()
            runtime.enable(7, 1)
            val work = runtime.begin(7, true)
            assertEquals(AutomaticBackupEffectKind.STOP, runtime.complete(work.ticket, if (mode == 0) 8 else 7, mode != 1, false).kind)
            assertFalse(runtime.failed)
            assertFalse(runtime.enabled)
            assertFalse(runtime.busy)
        }
        val runtime = AutomaticBackupRuntime()
        runtime.enable(7, 1)
        assertEquals(AutomaticBackupEffectKind.STOP, runtime.changed(8, true).kind)
        runtime.enable(7, 1)
        assertEquals(AutomaticBackupEffectKind.STOP, runtime.begin(7, false).kind)
    }
    @Test fun foreignAndCancelledTicketsCannotAffectNewWorkOrFailureMessages() {
        val runtime = AutomaticBackupRuntime()
        runtime.enable(7, 1)
        val old = runtime.begin(7, true)
        runtime.disable()
        runtime.enable(7, 1)
        val fresh = runtime.begin(7, true)
        val message = runtime.message
        assertEquals(AutomaticBackupEffectKind.NONE, runtime.complete(old.ticket, 8, false, false).kind)
        assertTrue(runtime.busy)
        assertEquals(message, runtime.message)
        assertEquals(60000, runtime.complete(fresh.ticket, 7, true, true).delayMillis)
        runtime.restoreFailed()
        val failure = runtime.message
        assertEquals(AutomaticBackupEffectKind.NONE, runtime.complete(fresh.ticket, 7, true, true).kind)
        assertEquals(failure, runtime.message)
        assertTrue(runtime.failed)
    }
    @Test fun invalidIntervalsDoNotEnableAndDisableIsIdempotent() {
        val runtime = AutomaticBackupRuntime()
        assertFalse(runtime.enable(7, 0))
        assertFalse(runtime.enable(7, 1441))
        assertFalse(runtime.enabled)
        assertEquals(AutomaticBackupEffectKind.NONE, runtime.begin(7, true).kind)
        assertEquals(AutomaticBackupEffectKind.STOP, runtime.disable().kind)
        assertEquals(AutomaticBackupEffectKind.STOP, runtime.disable().kind)
        assertEquals("AutomaticBackupRuntime(redacted)", runtime.toString())
    }
    @Test fun snapshotFailureRevokesTicketAndNeverPermitsLateSuccess() {
        val runtime = AutomaticBackupRuntime()
        runtime.enable(7, 1)
        val work = runtime.begin(7, true)
        runtime.fail()
        assertFalse(runtime.busy)
        assertTrue(runtime.failed)
        assertEquals(AutomaticBackupEffectKind.NONE, runtime.complete(work.ticket, 7, true, true).kind)
        assertTrue(runtime.failed)
    }
}
