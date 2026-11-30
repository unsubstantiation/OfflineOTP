package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableSurfaceNavigation
import com.fairuniversal.offlineotp.ui.portable.PortableVaultController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PortableSurfaceNavigationTest {
    @Test fun controllerOwnsDraftAndSnapshotsCannotMutateItsValues() {
        val controller = PortableVaultController()
        val seed = mutableMapOf("password" to "first", "label" to "account")
        controller.replaceDraft(seed)
        seed["password"] = "outside"
        assertEquals("first", controller.draftSnapshot()["password"])
        val snapshot = controller.draftSnapshot().toMutableMap()
        snapshot.clear()
        assertEquals("account", controller.draftSnapshot()["label"])
        controller.open("editor", 1, true)
        controller.change("label", "updated", true, false)
        assertEquals("updated", controller.draftSnapshot()["label"])
        controller.change("label", "rejected", false, false)
        assertEquals("updated", controller.draftSnapshot()["label"])
    }

    @Test fun draftLifecyclePreservesOnlyExplicitTransitionsAndCloseReleasesEverything() {
        val controller = PortableVaultController()
        controller.replaceDraft(mapOf("secret" to "value"))
        controller.open("editor", 1, true)
        assertEquals("value", controller.draftSnapshot()["secret"])
        controller.open("restore", 2, false)
        assertTrue(controller.draftSnapshot().isEmpty())
        controller.change("password", "secret", true, false)
        controller.close()
        assertTrue(controller.draftSnapshot().isEmpty())
        assertEquals("", controller.navigation.key)
        controller.open("editor", 3, true)
        assertTrue(controller.draftSnapshot().isEmpty())
    }

    @Test fun backupModeChangesDropOnlyCredentialsAndSelectionsAreNotDraftValues() {
        val controller = PortableVaultController()
        controller.open("automaticBackup", 1, false)
        controller.replaceDraft(mapOf("automaticPassword" to "secret", "automaticConfirmation" to "secret", "minutes" to "15"))
        controller.change("automaticVaultCopy", "true", true, false)
        assertEquals(mapOf("minutes" to "15", "automaticVaultCopy" to "true"), controller.draftSnapshot())
        controller.open("linScpImport", 1, false)
        controller.change("linScpImportSelected", "1,2", true, false)
        assertTrue(controller.draftSnapshot().isEmpty())
    }

    @Test fun controllerRejectsInactiveReadOnlyAndBusyChanges() {
        val controller = PortableVaultController()
        controller.navigation.open("editor", 1)
        assertTrue(controller.change("label", "a", true, false).accepted)
        assertFalse(controller.change("label", "a", false, false).accepted)
        controller.navigation.open("details", 1)
        assertFalse(controller.change("label", "a", true, false).accepted)
        controller.navigation.open("hardwareSeedCopy", 1)
        assertFalse(controller.change("seed", "a", true, true).accepted)
        assertTrue(controller.change("seed", "a", true, false).accepted)
        controller.navigation.close()
        assertFalse(controller.change("label", "a", true, false).accepted)
    }

    @Test fun controllerInvalidatesBackupCredentialsOnlyForActiveModeChanges() {
        val controller = PortableVaultController()
        controller.navigation.open("automaticBackup", 9)
        assertTrue(controller.change("automaticVaultCopy", "false", true, false).invalidateCredentialWork)
        assertFalse(controller.change("automaticPassword", "secret", true, false).invalidateCredentialWork)
        assertFalse(controller.change("automaticVaultCopy", "false", false, false).invalidateCredentialWork)
        controller.navigation.open("editor", 9)
        assertFalse(controller.change("automaticVaultCopy", "false", true, false).invalidateCredentialWork)
    }

    @Test fun controllerRoutesSelectionWithoutRetainingDraftSecretsOrLosingWideIndices() {
        val controller = PortableVaultController()
        controller.navigation.open("linScpImport", 1)
        val selection = controller.change("linScpImportSelected", "1,1,invalid,4294967296,-2,", true, false)
        assertTrue(selection.accepted)
        assertTrue(selection.replacesSelection)
        assertEquals(listOf("1", "4294967296", "-2"), selection.selectedIndices)
        val cleared = controller.change("linScpSelectedIndices", "", true, false)
        assertTrue(cleared.replacesSelection)
        assertTrue(cleared.selectedIndices.isEmpty())
        val password = controller.change("password", "sensitive", true, false)
        assertFalse(password.replacesSelection)
        assertTrue(password.selectedIndices.isEmpty())
        controller.navigation.open("passwordEdit:stable-id", 2)
        assertTrue(controller.change("password", "", true, false).accepted)
    }

    @Test fun navigationOwnsKeyAndGenerationAndCloseResetsBoth() {
        val navigation = PortableSurfaceNavigation()
        assertEquals("", navigation.key)
        navigation.open("editor", 42)
        assertEquals("editor", navigation.key)
        assertEquals(42L, navigation.generation)
        navigation.open("editor", 43)
        assertEquals(43L, navigation.generation)
        navigation.close()
        assertEquals("", navigation.key)
        assertEquals(0L, navigation.generation)
    }

    @Test fun leavingRestoreAndBackupRequestsCleanupButReopeningDoesNot() {
        val navigation = PortableSurfaceNavigation()
        navigation.open("restore", 1)
        assertFalse(navigation.cleanup("restore", false).cancelRestore)
        assertTrue(navigation.cleanup("editor", false).cancelRestore)
        assertTrue(navigation.cleanup("", true).cancelRestore)
        navigation.open("automaticBackup", 1)
        assertFalse(navigation.cleanup("automaticBackup", false).clearBackupSecrets)
        assertTrue(navigation.cleanup("sort", false).clearBackupSecrets)
        assertTrue(navigation.cleanup("", true).clearBackupSecrets)
        // Preparing effects must not publish the destination before host cleanup completes.
        assertEquals("automaticBackup", navigation.key)
    }

    @Test fun everyHardwareSurfaceCancelsOnLeavingIncludingAnotherHardwareSurface() {
        val navigation = PortableSurfaceNavigation()
        for (key in listOf("hardwareOath", "hardwareEnroll", "hardwareRemove", "hardwareSeedCopy")) {
            navigation.open(key, 1)
            assertFalse(navigation.cleanup(key, false).cancelHardware)
            assertTrue(navigation.cleanup("sort", false).cancelHardware)
            assertTrue(navigation.cleanup("", true).cancelHardware)
            assertTrue(navigation.cleanup(if (key == "hardwareOath") "hardwareEnroll" else "hardwareOath", false).cancelHardware)
        }
    }

    @Test fun importBuffersSurviveFlowTransitionsButNotDismissal() {
        val navigation = PortableSurfaceNavigation()
        for (key in listOf("restore", "fairEmailImport", "passwordImportChoice", "thunderbirdConfirm", "prefsConfirm")) {
            navigation.open(key, 1)
            assertFalse(navigation.cleanup("next", false).clearPendingImport)
            assertTrue(navigation.cleanup("", true).clearPendingImport)
        }
        navigation.open("uriImport", 1)
        assertFalse(navigation.cleanup("next", false).cancelMigrationImport)
        assertTrue(navigation.cleanup("", true).cancelMigrationImport)
        navigation.open("linScpImport", 1)
        assertFalse(navigation.cleanup("next", false).clearLinScpImport)
        assertTrue(navigation.cleanup("", true).clearLinScpImport)
    }

    @Test fun ordinaryAndClosedSurfacesDoNotRequestUnrelatedCleanup() {
        val navigation = PortableSurfaceNavigation()
        for (key in listOf("", "sort", "editor", "unknown-future-form")) {
            navigation.open(key, 1)
            val cleanup = navigation.cleanup("", true)
            assertFalse(cleanup.cancelRestore)
            assertFalse(cleanup.clearBackupSecrets)
            assertFalse(cleanup.cancelHardware)
            assertFalse(cleanup.cancelMigrationImport)
            assertFalse(cleanup.clearLinScpImport)
            assertFalse(cleanup.clearPendingImport)
        }
    }
}
