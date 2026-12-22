package com.fairuniversal.offlineotp.ui.theme

import com.fairuniversal.offlineotp.ui.portable.PortableAppearance
import kotlin.test.Test
import kotlin.test.assertEquals

class ForestAppearanceMappingTest {
    private fun expected(value: String) = when (value) {
        PortableAppearance.LIGHT -> ForestAppearance.Light
        PortableAppearance.DARK -> ForestAppearance.Dark
        PortableAppearance.BLACK -> ForestAppearance.Black
        else -> ForestAppearance.System
    }

    @Test fun theRendererReadsTheSameVocabularyTheSettingsPageDoes() {
        // The settings page decides a stored value's mode with `PortableAppearance`; the window paints from
        // `forestAppearanceFrom`. One vocabulary means the two cannot disagree about what "auto" is.
        val stored = PortableAppearance.themes + listOf(PortableAppearance.SYSTEM, PortableAppearance.AUTO,
            " Light ", "BLACK", "")
        for (value in stored) {
            assertEquals(expected(PortableAppearance.value(value)), forestAppearanceFrom(value), value)
        }
        assertEquals(ForestAppearance.System, forestAppearanceFrom(null))
        // Anything unknown follows the OS — the safe default, matching the page's row state.
        assertEquals(ForestAppearance.System, forestAppearanceFrom("purple"))
        assertEquals(PortableAppearance.mode("purple"), PortableAppearance.AUTO)
    }

    @Test fun storedAutomaticAndManualPairsResolveToTheSameThemeOnEveryHost() {
        assertEquals(ForestAppearance.Black, forestAppearanceFor("system", null, blackAuto = true, systemDark = true))
        assertEquals(ForestAppearance.Dark, forestAppearanceFor("system", null, blackAuto = false, systemDark = true))
        assertEquals(ForestAppearance.Light, forestAppearanceFor("system", null, blackAuto = true, systemDark = false))
        assertEquals(ForestAppearance.Light, forestAppearanceFor("manual", "light", blackAuto = true, systemDark = true))
        assertEquals(ForestAppearance.Dark, forestAppearanceFor("manual", "dark", blackAuto = false, systemDark = false))
        assertEquals(ForestAppearance.Black, forestAppearanceFor("manual", "black", blackAuto = false, systemDark = false))
    }

    @Test fun eachAppearanceSelectsItsSharedColorScheme() {
        assertEquals(ForestLightPalette.background, forestColorSchemeFor(ForestAppearance.Light, systemDark = true).background)
        assertEquals(ForestPalette.background, forestColorSchemeFor(ForestAppearance.Dark, systemDark = false).background)
        assertEquals(ForestBlackPalette.background, forestColorSchemeFor(ForestAppearance.Black, systemDark = false).background)
        assertEquals(ForestPalette.background, forestColorSchemeFor(ForestAppearance.System, systemDark = true).background)
        assertEquals(ForestLightPalette.background, forestColorSchemeFor(ForestAppearance.System, systemDark = false).background)
    }
}
