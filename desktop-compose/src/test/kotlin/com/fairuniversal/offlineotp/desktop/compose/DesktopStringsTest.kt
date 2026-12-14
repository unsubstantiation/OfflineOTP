package com.fairuniversal.offlineotp.desktop.compose

import com.fairuniversal.offlineotp.ui.vault.SharedVaultStrings
import org.junit.Assert.assertEquals
import org.junit.Test

class DesktopStringsTest {
    @Test fun vaultWordingUsesTheSameFullResolverAsAndroid() {
        val expected = SharedVaultStrings.of(DesktopStrings.locale)
        assertEquals(expected.tools, DesktopStrings.vault.tools)
        assertEquals(expected.searchHint, DesktopStrings.vault.searchHint)
        assertEquals(expected.copyAction, DesktopStrings.vault.copyAction)
        assertEquals(expected.counterLabel, DesktopStrings.vault.counterLabel)
        assertEquals(expected.secondsRemaining(12), DesktopStrings.vault.secondsRemaining(12))
    }

    @Test fun translatedVaultFieldsAndEnglishFallbackComeFromSharedResolver() {
        val german = DesktopStrings.vaultFor("de")
        assertEquals("Token kopieren", german.copyAction)
        assertEquals("Sortieren", german.sortAction)
        assertEquals(SharedVaultStrings.of("de").searchHint, german.searchHint)
        assertEquals(SharedVaultStrings.of(null).copyAction, DesktopStrings.vaultFor("missing").copyAction)
    }
}
