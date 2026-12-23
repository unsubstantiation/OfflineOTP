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
        // Absent and unknown values are the shared default, matching the page's row state.
        assertEquals(ForestAppearance.Dark, forestAppearanceFrom(null))
        assertEquals(ForestAppearance.Dark, forestAppearanceFrom("purple"))
        assertEquals(PortableAppearance.MANUAL, PortableAppearance.mode("purple"))
    }

    @Test fun storedAutomaticAndManualPairsResolveToTheSameThemeOnEveryHost() {
        assertEquals(ForestAppearance.Black, forestAppearanceFor("system", null, blackAuto = true, systemDark = true))
        assertEquals(ForestAppearance.Dark, forestAppearanceFor("system", null, blackAuto = false, systemDark = true))
        assertEquals(ForestAppearance.Light, forestAppearanceFor("system", null, blackAuto = true, systemDark = false))
        assertEquals(ForestAppearance.Light, forestAppearanceFor("manual", "light", blackAuto = true, systemDark = true))
        assertEquals(ForestAppearance.Dark, forestAppearanceFor("manual", "dark", blackAuto = false, systemDark = false))
        assertEquals(ForestAppearance.Black, forestAppearanceFor("manual", "black", blackAuto = false, systemDark = false))
    }

    @Test fun theAppsOwnRolesAndMaterialsRolesComeFromOneAppearance() {
        // The two halves were resolved separately, so light text fields sat on dark pages.
        for (appearance in ForestAppearance.entries) for (blackInAuto in listOf(true, false))
            for (systemDark in listOf(true, false)) {
                val effective = resolveForestAppearance(appearance, blackInAuto, systemDark)
                val colors = forestColorsFor(effective)
                val scheme = forestColorSchemeFor(effective, systemDark)
                val case = "$appearance blackInAuto=$blackInAuto systemDark=$systemDark"
                assertEquals(colors.background, scheme.background, case)
                assertEquals(colors.surface, scheme.surface, case)
                assertEquals(colors.surfaceElevated, scheme.surfaceContainerHigh, case)
                assertEquals(colors.textPrimary, scheme.onSurface, case)
                assertEquals(colors.warning, scheme.error, case)
            }
        assertEquals(ForestLightColors, forestColorsFor(ForestAppearance.Light))
        assertEquals(ForestBlackColors, forestColorsFor(ForestAppearance.Black))
    }

    @Test fun aSystemWithoutALightDarkSettingKeepsTheDefaultLook() {
        try {
            ForestThemeState.applyStored("system", blackAuto = false)
            assertEquals(ForestAppearance.Light, ForestThemeState.resolve(systemDark = false))
            ForestThemeState.applyOsSupport(reportsAppearance = false)
            assertEquals(ForestAppearance.Dark, ForestThemeState.resolve(systemDark = false))
            ForestThemeState.applyStored("light", blackAuto = false)
            assertEquals(ForestAppearance.Light, ForestThemeState.resolve(systemDark = false))
        } finally {
            ForestThemeState.applyOsSupport(reportsAppearance = true)
            ForestThemeState.applyStored(null, blackAuto = false)
        }
    }

    @Test fun eachAppearanceSelectsItsSharedColorScheme() {
        assertEquals(ForestLightColors.background, forestColorSchemeFor(ForestAppearance.Light, systemDark = true).background)
        assertEquals(ForestDarkColors.background, forestColorSchemeFor(ForestAppearance.Dark, systemDark = false).background)
        assertEquals(ForestBlackColors.background, forestColorSchemeFor(ForestAppearance.Black, systemDark = false).background)
        assertEquals(ForestDarkColors.background, forestColorSchemeFor(ForestAppearance.System, systemDark = true).background)
        assertEquals(ForestLightColors.background, forestColorSchemeFor(ForestAppearance.System, systemDark = false).background)
    }
}
