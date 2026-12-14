package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackupSnapshotSubmissionTest {
    private fun controller() = PortableVaultController().also {
        it.open(VaultSurfaceKeys.BACKUP_EXPORT_DIALOG, 7, false)
        it.replaceDraft(mapOf("backupPassword" to "separate", "backupConfirm" to "separate",
            "migrationPassword" to "current", "public" to "kept"))
    }

    @Test fun snapshotNeedsNoExportPasswordAndScrubsUnusedCredentials() {
        val controller = controller()
        val request = assertNotNull(controller.beginBackupSnapshot(false, 7, true))
        assertEquals(BackupExportMode.FULL_VAULT_COPY, request.mode)
        assertNull(request.takePassword())
        assertEquals(mapOf("public" to "kept"), controller.draftSnapshot())
        assertTrue(controller.backupExportSurface().busy)
        assertNull(controller.beginBackupExport(7, true))
        assertTrue(controller.completeBackupExport(request, true, null, 7, true).closeSurface)
    }

    @Test fun migrationHasOneShotCurrentCredentialsAndSingleCompletion() {
        val controller = controller()
        val request = assertNotNull(controller.beginBackupSnapshot(true, 7, true))
        assertEquals(BackupExportMode.MIGRATE_VAULT_COPY, request.mode)
        assertEquals("current", request.takePassword())
        assertNull(request.takePassword())
        assertNull(controller.beginBackupSnapshot(false, 7, true))
        val failed = controller.completeBackupExport(request, false, "safe failure", 7, true)
        assertTrue(failed.accepted)
        assertFalse(failed.closeSurface)
        assertFalse(controller.completeBackupExport(request, true, null, 7, true).accepted)
        assertNull(controller.beginBackupSnapshot(true, 7, true)) // No retained migration password.
        assertNotNull(controller.beginBackupSnapshot(false, 7, true))
    }

    @Test fun staleAndClosedSnapshotCannotBeOfferedToTheShareCapability() {
        for (reason in 0..2) {
            val controller = controller()
            val request = assertNotNull(controller.beginBackupSnapshot(true, 7, true))
            if (reason == 0) controller.close()
            val completion = controller.completeBackupExport(request, true, null, if (reason == 1) 8 else 7, reason != 2)
            assertFalse(completion.accepted)
            assertFalse(completion.closeSurface)
            assertNull(request.takePassword())
            assertFalse(controller.submitting)
        }
    }

    @Test fun portableConfirmationEpochPolicyIsCommonForFixedAndDynamicEditors() {
        for (surface in listOf(VaultSurfaceKeys.EDITOR, VaultSurfaceKeys.DELETE,
            VaultSurfaceKeys.BACKUP_EXPORT_DIALOG, VaultSurfaceKeys.PASSWORD_CHANGE, "passwordEdit:2")) {
            val controller = PortableVaultController().also { it.open(surface, 7, false) }
            assertTrue(controller.confirmSurfaceAdmission(7).accepted)
            val stale = controller.confirmSurfaceAdmission(8)
            assertFalse(stale.accepted)
            assertTrue(stale.closeSurface)
            assertTrue(stale.message.isNotBlank())
        }
    }
}
