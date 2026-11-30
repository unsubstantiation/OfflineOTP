package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableSurfaceNavigation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PortableSurfaceNavigationTest {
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
