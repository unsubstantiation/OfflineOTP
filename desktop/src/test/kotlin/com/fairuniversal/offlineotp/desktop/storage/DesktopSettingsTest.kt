/*
 * Copyright (c) 2026 unsubstantiation (fairuniversal.com)
 *
 * Headless vectors for the properties-backed desktop settings port: typed accessors, defaults,
 * removal and persistence across a freshly loaded instance.
 */
package com.fairuniversal.offlineotp.desktop.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.fairuniversal.offlineotp.Utilities.PreferencesExport
import java.io.File
import java.nio.file.Files

class DesktopSettingsTest {

    private fun newSettings(): Pair<File, DesktopSettings> {
        val dir = Files.createTempDirectory("offlineotp-settings-").toFile()
        val file = File(dir, DesktopStorage.SETTINGS_FILE)
        return Pair(file, DesktopSettings(file))
    }

    @Test
    fun stringsAndIntsRoundTripAndUseDefaults() {
        val (file, settings) = newSettings()
        assertEquals("fallback", settings.getString("missing", "fallback"))
        assertEquals(42, settings.getInt("missing-int", 42))

        settings.putString(PreferencesExport.UI_LANGUAGE, "pt_BR")
        settings.putInt(PreferencesExport.UI_LABEL_SIZE_SP, 18)

        assertEquals("pt_BR",
            settings.getString(PreferencesExport.UI_LANGUAGE, ""))
        assertEquals(18, settings.getInt(PreferencesExport.UI_LABEL_SIZE_SP, 0))
        assertTrue(file.exists())
    }

    @Test
    fun valuesPersistAcrossANewInstanceAndCanBeRemoved() {
        val (file, settings) = newSettings()
        settings.putString(PreferencesExport.UI_LANGUAGE, "sv")
        settings.putInt(PreferencesExport.UI_LABEL_SIZE_SP, 22)

        val reloaded = DesktopSettings(file)
        assertEquals("sv", reloaded.getString(PreferencesExport.UI_LANGUAGE, ""))
        assertEquals(22, reloaded.getInt(PreferencesExport.UI_LABEL_SIZE_SP, 0))

        reloaded.remove(PreferencesExport.UI_LANGUAGE)
        assertEquals("", reloaded.getString(PreferencesExport.UI_LANGUAGE, ""))

        val afterRemoval = DesktopSettings(file)
        assertEquals("", afterRemoval.getString(PreferencesExport.UI_LANGUAGE, ""))
        assertEquals(22, afterRemoval.getInt(PreferencesExport.UI_LABEL_SIZE_SP, 0))
    }
}
