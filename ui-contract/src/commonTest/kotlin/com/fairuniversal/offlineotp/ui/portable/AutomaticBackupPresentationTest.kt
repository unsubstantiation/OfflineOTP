package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

class AutomaticBackupPresentationTest {
    private fun state(enabled: Boolean, busy: Boolean, copy: Boolean, remembered: Boolean) =
        PortableAutomaticBackupState(enabled, busy, copy, 37, 19, "private-folder", "localized-status", remembered)

    @Test fun serviceAndWordsRemainTypedAcrossProjectionAndSubmissionDecoration() {
        for (enabled in listOf(false, true)) for (busy in listOf(false, true))
            for (copy in listOf(false, true)) for (remembered in listOf(false, true)) {
                val service = state(enabled, busy, copy, remembered)
                val words = PortableAutomaticBackupStrings(title = "localized-title", encryption = "same-word",
                    vaultCopyEncryption = "same-word", backupPasswordEncryption = "same-word")
                val owner = PortableAutomaticBackupSurfaces().also { it.strings = words }
                val projected = owner.settings(service, emptyMap())
                assertTrue(projected.automaticBackup?.state === service)
                assertTrue(projected.automaticBackup?.words === words)
                assertEquals(enabled, projected.automaticBackup?.state?.enabled)
                assertEquals(copy, projected.automaticBackup?.state?.vaultCopy)
                assertEquals(37L, projected.automaticBackup?.state?.minutes)
                assertEquals(19L, projected.automaticBackup?.state?.keep)
                assertEquals("localized-title", projected.title)
                val decorated = projected.copy(busy = true, message = "localized-error")
                assertTrue(decorated.automaticBackup === projected.automaticBackup)
                assertFalse(projected.automaticBackup.toString().contains("private-folder"))
            }
    }

    @Test fun controllerUsesLocalizedAutomaticCatalogueAndPreservesItsTypedMetadata() {
        val controller = PortableVaultController()
        val words = PortableAutomaticBackupStrings(title = "localized-title", chooseFolder = "localized-choose")
        controller.surfaceStrings = VaultSurfaceStrings(automaticBackup = words)
        val projected = controller.automaticBackupSurface(state(false, false, true, false))
        assertEquals("localized-title", projected.title)
        assertTrue(projected.automaticBackup?.words === words)
        assertEquals("localized-choose", projected.sections.flatMap { it.rows }.first { it.key == "automaticChooseFolder" }.title)
        assertNull(PortableSurfaceState("unrelated", "", emptyList()).automaticBackup)
    }
}
