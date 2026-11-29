package com.fairuniversal.offlineotp.domain

import kotlin.test.*

class BackupAutomationPolicyTest {
    private val policy = BackupAutomationPolicy()
    // Configuration vectors from desktop/src/test/resources/golden/automatic-backup-options.json.
    @Test fun configurationContract() {
        assertEquals(15, policy.defaultMinutes, "default interval")
        assertEquals(10, policy.defaultRetention, "default retention")
        assertEquals(1000L, policy.changeDelayMillis, "coalescing delay")
        assertEquals(true, policy.valid(15, 10, 8, true), "default")
        assertEquals(true, policy.valid(1, 1, 1, true), "minimum")
        assertEquals(true, policy.valid(1440, 100, 1024, true), "maximum")
        assertEquals(false, policy.valid(0, 10, 8, true), "zero interval")
        assertEquals(false, policy.valid(-1, 10, 8, true), "negative interval")
        assertEquals(false, policy.valid(1441, 10, 8, true), "long interval")
        assertEquals(false, policy.valid(15, 0, 8, true), "zero retention")
        assertEquals(false, policy.valid(15, 101, 8, true), "long retention")
        assertEquals(false, policy.valid(15, 10, 0, true), "empty password")
        assertEquals(false, policy.valid(15, 10, 1025, true), "oversized password")
        assertEquals(false, policy.valid(15, 10, 8, false), "mismatch")
    }
    @Test fun passwordBoundsUseUtf16UnitsNotGraphemeClusters() {
        assertTrue(policy.valid(15, 10, "🔐".repeat(512).length, true))
        assertFalse(policy.valid(15, 10, "🔐".repeat(513).length, true))
        assertFalse(policy.valid(15, 10, -1, true))
        assertFalse(policy.valid(Int.MAX_VALUE, 10, 8, true))
        assertFalse(policy.valid(15, Int.MAX_VALUE, 8, true))
    }
    @Test fun changeCoalescingAndCatchupUsePolicyDelay() {
        val schedule = AutomaticBackupSchedule()
        assertTrue(schedule.enable(7, policy.defaultMinutes))
        assertEquals(policy.changeDelayMillis, schedule.changed(7, true), "initial deadline")
        assertEquals(-1L, schedule.changed(7, true), "do not postpone deadline")
        val ticket = schedule.begin(7, true)
        assertTrue(ticket > 0)
        assertEquals(0L, schedule.begin(7, true), "no overlap")
        assertEquals(-1L, schedule.changed(7, true), "change during work")
        assertEquals(policy.changeDelayMillis, schedule.complete(ticket, 7, true, true), "catchup")
        assertEquals(-1L, schedule.changed(7, true), "do not postpone catchup")
        val catchup = schedule.begin(7, true)
        assertEquals(900000L, schedule.complete(catchup, 7, true, true), "normal interval")
    }
    @Test fun staleAndLockedWorkCannotRestartScheduling() {
        val schedule = AutomaticBackupSchedule()
        assertFalse(schedule.enable(1, 0))
        assertTrue(schedule.enable(1, 1))
        val old = schedule.begin(1, true)
        schedule.disable()
        assertTrue(schedule.enable(1, 2))
        val current = schedule.begin(1, true)
        assertEquals(-1L, schedule.complete(old, 1, true, true), "stale completion")
        assertTrue(schedule.busy)
        assertEquals(-1L, schedule.complete(current, 1, false, true), "locked session")
        assertFalse(schedule.enabled)
        assertEquals(0L, schedule.begin(1, true), "cannot restart after lock")
        assertEquals(-1L, schedule.changed(1, true), "cannot schedule after lock")
    }
}
