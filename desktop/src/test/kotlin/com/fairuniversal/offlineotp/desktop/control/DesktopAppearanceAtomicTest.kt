package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.desktop.storage.DesktopStorage
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopAppearanceAtomicTest {
    @Test fun pairReopensTogetherAndFixedThemeClearsBlackAuto() {
        val dir = Files.createTempDirectory("appearance-pair-").toFile()
        try {
            val controller = VaultController(DesktopStorage.open(dir))
            assertTrue(controller.trySaveAppearance("system", true))
            val reopened = VaultController(DesktopStorage.open(dir))
            assertEquals("system", reopened.savedTheme()); assertTrue(reopened.savedThemeBlackAuto())
            assertTrue(controller.trySaveAppearance(" DARK ", true))
            val fixed = VaultController(DesktopStorage.open(dir))
            assertEquals("dark", fixed.savedTheme()); assertFalse(fixed.savedThemeBlackAuto())
        } finally { dir.deleteRecursively() }
    }

    @Test fun invalidThemeOrDiskFailureCannotPartiallyChangeThePair() {
        val dir = Files.createTempDirectory("appearance-failure-").toFile()
        try {
            val controller = VaultController(DesktopStorage.open(dir))
            assertTrue(controller.trySaveAppearance("system", true))
            val file = java.io.File(dir, DesktopStorage.SETTINGS_FILE)
            val before = file.readBytes()
            assertFalse(controller.trySaveAppearance("unsupported", false))
            assertTrue(before.contentEquals(file.readBytes()))
            dir.deleteRecursively(); dir.writeText("block writes")
            assertFalse(controller.trySaveAppearance("light", false))
            assertEquals("system", controller.savedTheme()); assertTrue(controller.savedThemeBlackAuto())
        } finally { dir.deleteRecursively() }
    }
}
