package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExportSelectionPresentationTest {
    private val words = VaultExportStrings().also {
        it.noBrowserPasswords = "no browser"; it.noArchives = "no archive"; it.noSshBossCandidates = "no ssh"
    }
    private fun plan(action: String, groups: Int = 0, foreign: Int = 0, archives: Int = 0, ssh: Int = 0,
                     permitted: Boolean = true, busy: Boolean = false, epoch: Long = 7) =
        ExportSelectionPresentation.plan(action, groups, foreign, archives, ssh, permitted, busy, "backups", 7, epoch, words)

    @Test fun emptyBrowserPlanNeverFallsThroughToDirectExport() {
        val empty = plan("csvExport")
        assertFalse(empty.accepted); assertNull(empty.surface); assertEquals("no browser", empty.message)
        for (snapshot in listOf(Triple(1, 0, 0), Triple(0, 1, 0), Triple(0, 0, 1))) {
            val selection = plan("csvExport", snapshot.first, snapshot.second, snapshot.third)
            assertTrue(selection.accepted); assertEquals("passwordExport", selection.surface)
            assertFalse(selection.requiresSshBossSnapshot)
        }
    }
    @Test fun archiveAndSshSelectionRequireTheirOwnCandidates() {
        assertEquals("no archive", plan("archiveExport", ssh = 1).message)
        assertEquals("no ssh", plan("sshBossExport", archives = 1).message)
        assertEquals("archiveExport", plan("archiveExport", archives = 1).surface)
        val ssh = plan("sshBossExport", ssh = 1)
        assertEquals("sshBossExport", ssh.surface); assertTrue(ssh.requiresSshBossSnapshot)
    }
    @Test fun countsCannotOverrideAuthorityOrSubmittingAndUnknownActionsAreRejected() {
        for (action in listOf("csvExport", "archiveExport", "sshBossExport")) {
            assertTrue(ExportSelectionPresentation.handles(action))
            assertFalse(plan(action, 1, 1, 1, 1, permitted = false).accepted)
            assertFalse(plan(action, 1, 1, 1, 1, busy = true).accepted)
            assertFalse(plan(action, 1, 1, 1, 1, epoch = 8).accepted)
        }
        assertFalse(ExportSelectionPresentation.handles("unknown"))
        assertFalse(plan("unknown", 1, 1, 1, 1).accepted)
    }
}
