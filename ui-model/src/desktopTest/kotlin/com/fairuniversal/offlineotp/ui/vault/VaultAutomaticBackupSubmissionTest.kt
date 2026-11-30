package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultAutomaticBackupSubmissionTest {
    private fun state(copy: Boolean = false, enabled: Boolean = false, busy: Boolean = false) =
        PortableAutomaticBackupState(enabled, busy, copy, 15, 10, "folder", "status", true)
    private fun controller() = PortableVaultController().also {
        it.open("automaticBackup", 8, false)
        it.replaceDraft(mapOf("automaticPassword" to "secret", "automaticConfirmation" to "secret"))
    }
    @Test fun validatesWholeFormAndCredentialsAreRedactedOneUse() {
        val c = controller()
        val r = checkNotNull(c.beginAutomaticBackup("enable", state(), 8, true))
        assertFalse(c.draftSnapshot().containsKey("automaticPassword"))
        assertFalse(r.toString().contains("secret"))
        assertEquals("secret", r.takePassword())
        assertEquals(null, r.takePassword())
        assertEquals(15L, r.minutes)
        assertEquals(10L, r.keep)
        assertTrue(c.automaticBackupSurface(state()).busy)
        assertEquals(null, c.beginAutomaticBackup("disable", state(), 8, true))
        assertFalse(c.change("automaticKeep", "1", true, false).accepted)
        assertTrue(c.completeAutomaticBackup(r, true, true, 8, true).accepted)
        assertFalse(c.completeAutomaticBackup(r, true, true, 8, true).accepted)
    }
    @Test fun invalidTimingPasswordAndAdmissionNeverCreateRequests() {
        for ((key, value) in listOf("automaticMinutes" to "0", "automaticMinutes" to "1441", "automaticMinutes" to "oops",
            "automaticMinutes" to "9223372036854775808", "automaticKeep" to "0", "automaticKeep" to "101",
            "automaticPassword" to "", "automaticPassword" to "x".repeat(1025), "automaticConfirmation" to "mismatch")) {
            val c = controller()
            c.change(key, value, true, false)
            assertEquals(null, c.beginAutomaticBackup("enable", state(), 8, true))
            assertFalse(c.draftSnapshot().containsKey("automaticPassword"))
        }
        assertEquals(null, controller().beginAutomaticBackup("unknown", state(), 8, true))
        assertEquals(null, controller().beginAutomaticBackup("enable", state(), 9, true))
        assertEquals(null, controller().beginAutomaticBackup("enable", state(), 8, false))
        assertEquals(null, controller().beginAutomaticBackup("enable", state(enabled = true), 8, true))
        assertEquals(null, controller().beginAutomaticBackup("enable", state(busy = true), 8, true))
    }
    @Test fun vaultCopyIgnoresAndDropsHiddenPasswordsAndBoundaryTimingIsAccepted() {
        for ((minutes, keep) in listOf("1" to "1", "1440" to "100")) {
            val c = controller()
            c.change("automaticVaultCopy", "true", true, false)
            c.change("automaticMinutes", minutes, true, false)
            c.change("automaticKeep", keep, true, false)
            val r = checkNotNull(c.beginAutomaticBackup("enable", state(), 8, true))
            assertTrue(r.vaultCopy)
            assertEquals("", r.takePassword())
        }
    }
    @Test fun disableFailureWarnsAboutSavedConfigurationAndRetryClearsDraftOnlyOnSuccess() {
        val c = controller()
        c.change("automaticMinutes", "30", true, false)
        val r = checkNotNull(c.beginAutomaticBackup("disable", state(enabled = true, busy = true), 8, true))
        val failure = c.completeAutomaticBackup(r, false, false, 8, true)
        assertTrue(failure.message.contains("later unlock"))
        assertEquals("30", c.draftSnapshot()["automaticMinutes"])
        val retry = checkNotNull(c.beginAutomaticBackup("disable", state(), 8, true))
        assertEquals("", c.completeAutomaticBackup(retry, true, false, 8, true).message)
        assertFalse(c.draftSnapshot().containsKey("automaticMinutes"))
    }
    @Test fun cancellationAndStaleSessionRejectResultsAndReleaseCredentials() {
        for (mode in 0..3) {
            val c = controller()
            val r = checkNotNull(c.beginAutomaticBackup("enable", state(), 8, true))
            if (mode == 0) c.close()
            if (mode == 1) c.open("automaticBackup", 8, false)
            assertFalse(c.completeAutomaticBackup(r, true, true, if (mode == 2) 9 else 8, mode != 3).accepted)
            assertEquals(null, r.takePassword())
        }
    }
    @Test fun projectionPreservesSafetyWordingAndSelectsOnlyApplicableControls() {
        val c = controller()
        val disabled = c.automaticBackupSurface(state(copy = true))
        val rows = disabled.sections.flatMap { it.rows }
        assertTrue(rows.any { it.key == "automaticInfo" && it.detail.contains("never while locked") })
        assertTrue(rows.none { it.key == "automaticPassword" })
        assertTrue(rows.any { it.key == "automaticDisable" })
        val active = c.automaticBackupSurface(state(enabled = true, busy = true)).sections.flatMap { it.rows }
        assertTrue(active.none { it.key == "automaticEnable" })
        assertTrue(active.any { it.key == "automaticRun" && !it.enabled })
    }
    @Test fun runAndFolderActionsRequireCurrentIdleSettingsAndEnableSuccessRequiresHandoff() {
        val c = controller()
        assertTrue(c.automaticBackupActionAllowed("chooseFolder", state(), 8, true))
        assertFalse(c.automaticBackupActionAllowed("run", state(), 8, true))
        assertTrue(c.automaticBackupActionAllowed("run", state(enabled = true), 8, true))
        assertFalse(c.automaticBackupActionAllowed("run", state(enabled = true, busy = true), 8, true))
        assertFalse(c.automaticBackupActionAllowed("chooseFolder", state(), 9, true))
        assertFalse(c.automaticBackupActionAllowed("chooseFolder", state(), 8, false))
        val r = checkNotNull(c.beginAutomaticBackup("enable", state(), 8, true))
        assertFalse(c.automaticBackupActionAllowed("chooseFolder", state(), 8, true))
        assertTrue(c.completeAutomaticBackup(r, true, true, 8, true).message.isNotEmpty())
        assertEquals(null, r.takePassword())
    }

}
