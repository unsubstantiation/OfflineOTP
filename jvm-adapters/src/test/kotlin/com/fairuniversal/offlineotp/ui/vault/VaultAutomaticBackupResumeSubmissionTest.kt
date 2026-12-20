package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultAutomaticBackupResumeSubmissionTest {
    private class Port : PortableAutomaticBackupResumePort {
        var generation = 7L
        var permitted = true
        var enabled = false
        var failed = false
        var remembered = true
        var settingsBusy = false
        var loads = 0
        var resumes = 0
        var discards = 0
        var failures = 0
        var loadFailed = false
        var present = true
        var resumed = true
        var loadAction: (() -> Unit)? = null
        var resumeAction: (() -> Unit)? = null
        override fun backupResumeContext() = PortableAutomaticBackupResumeContext(generation, permitted, enabled, failed, remembered, settingsBusy)
        override fun loadBackupResumeConfiguration(generation: Long): PortableAutomaticBackupResumeLoad {
            loads++
            loadAction?.invoke()
            return PortableAutomaticBackupResumeLoad(if (!present) null else object : PortableAutomaticBackupResumeConfiguration {
                override fun resume(generation: Long): Boolean {
                    assertEquals(this@Port.generation, generation)
                    resumes++
                    resumeAction?.invoke()
                    if (resumed) enabled = true
                    return resumed
                }
                override fun discard() { discards++ }
            }, loadFailed)
        }
        override fun reportBackupResumeFailure() { failures++; failed = true }
    }
    @Test fun loadsAndResumesOnlyForAnEligibleSessionThenReleasesCapability() {
        val c = PortableAutomaticBackupResumeController()
        val p = Port()
        p.loadAction = { assertTrue(c.busy); assertFalse(c.restore(p)) }
        assertTrue(c.restore(p))
        assertEquals(1, p.loads)
        assertEquals(1, p.resumes)
        assertEquals(1, p.discards)
        assertEquals(0, p.failures)
        assertFalse(c.busy)
        assertFalse(c.restore(p))
        assertEquals(1, p.loads)
    }
    @Test fun lockedEnabledFailedMissingAndSettingsBusySessionsNeverLoad() {
        for (mode in 0..4) {
            val c = PortableAutomaticBackupResumeController()
            val p = Port()
            when (mode) { 0 -> p.permitted = false; 1 -> p.enabled = true; 2 -> p.failed = true; 3 -> p.remembered = false; else -> p.settingsBusy = true }
            assertFalse(c.restore(p))
            assertEquals(0, p.loads)
        }
    }
    @Test fun lateLoadCannotResumeAfterCancelLockGenerationOrUserSettingsChange() {
        for (mode in 0..4) {
            val c = PortableAutomaticBackupResumeController()
            val p = Port()
            p.loadAction = { when (mode) { 0 -> c.cancel(); 1 -> p.permitted = false; 2 -> p.generation++; 3 -> p.enabled = true; else -> p.settingsBusy = true } }
            assertFalse(c.restore(p))
            assertEquals(0, p.resumes)
            assertEquals(1, p.discards)
            assertEquals(0, p.failures)
            assertFalse(c.busy)
        }
    }
    @Test fun loadAndResumeFailuresReportOnlyForTheCurrentSessionAndMissingRecordIsNotFailure() {
        for (mode in 0..2) {
            val c = PortableAutomaticBackupResumeController()
            val p = Port()
            when (mode) { 0 -> p.loadFailed = true; 1 -> p.resumed = false; else -> p.present = false }
            assertFalse(c.restore(p))
            assertEquals(if (mode == 2) 0 else 1, p.failures)
            assertEquals(if (mode == 2) 0 else 1, p.discards)
        }
    }
    @Test fun revokedResumeCompletionCannotPublishSuccessOrOverwriteNewFailureState() {
        for (mode in 0..3) {
            val c = PortableAutomaticBackupResumeController()
            val p = Port()
            p.resumeAction = { when (mode) { 0 -> c.cancel(); 1 -> p.permitted = false; 2 -> p.generation++; else -> p.failed = true } }
            assertFalse(c.restore(p))
            assertEquals(1, p.discards)
            assertEquals(0, p.failures)
        }
    }
    @Test fun capabilityExceptionsAreSanitizedAndAlwaysDiscarded() {
        val c = PortableAutomaticBackupResumeController()
        val p = Port()
        p.resumeAction = { error("secret password or path") }
        assertFalse(c.restore(p))
        assertEquals(1, p.failures)
        assertEquals(1, p.discards)
        assertFalse(c.busy)
        assertEquals("PortableAutomaticBackupResumeController(redacted)", c.toString())
    }
}
