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

    private fun expectedColorsFor(appearance: ForestAppearance) = when (appearance) {
        ForestAppearance.Light -> ForestLightColors
        ForestAppearance.Black -> ForestBlackColors
        ForestAppearance.Dark, ForestAppearance.System -> ForestDarkColors
    }

    @Test fun theRendererReadsTheSameVocabularyTheSettingsPageDoes() {
        val stored = PortableAppearance.values + listOf(" Light ", "BLACK", "")
        for (value in stored) {
            assertEquals(expected(PortableAppearance.value(value)), forestAppearanceFrom(value), value)
        }
        // Absent and unknown values are the shared default, matching the page's row state.
        assertEquals(ForestAppearance.Dark, forestAppearanceFrom(null))
        assertEquals(ForestAppearance.Dark, forestAppearanceFrom("purple"))
    }

    @Test fun theBlackFlagAppliesOnlyWhileFollowingADarkOs() {
        assertEquals(ForestAppearance.Black, resolveForestAppearance(ForestAppearance.System, blackInAuto = true, systemDark = true))
        assertEquals(ForestAppearance.Dark, resolveForestAppearance(ForestAppearance.System, blackInAuto = false, systemDark = true))
        assertEquals(ForestAppearance.Light, resolveForestAppearance(ForestAppearance.System, blackInAuto = true, systemDark = false))
        assertEquals(ForestAppearance.Light, resolveForestAppearance(ForestAppearance.Light, blackInAuto = true, systemDark = true))
        assertEquals(ForestAppearance.Dark, resolveForestAppearance(ForestAppearance.Dark, blackInAuto = true, systemDark = true))
    }

    @Test fun theAppsOwnRolesResolveFromOneAppearance() {
        // The app's colours come from one resolved appearance; blackInAuto and systemDark only
        // choose which appearance that is — never a second, drifting palette (the bug this guard
        // caught: light text fields sat on dark pages when the two halves resolved separately).
        for (appearance in ForestAppearance.entries) for (blackInAuto in listOf(true, false))
            for (systemDark in listOf(true, false)) {
                val effective = resolveForestAppearance(appearance, blackInAuto, systemDark)
                val case = "$appearance blackInAuto=$blackInAuto systemDark=$systemDark"
                assertEquals(expectedColorsFor(effective), forestColorsFor(effective), case)
            }
        assertEquals(ForestLightColors, forestColorsFor(ForestAppearance.Light))
        assertEquals(ForestDarkColors, forestColorsFor(ForestAppearance.Dark))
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

    @Test fun eachAppearanceSelectsItsSharedColors() {
        assertEquals(ForestLightColors.background, forestColorsFor(ForestAppearance.Light).background)
        assertEquals(ForestDarkColors.background, forestColorsFor(ForestAppearance.Dark).background)
        assertEquals(ForestBlackColors.background, forestColorsFor(ForestAppearance.Black).background)
        assertEquals(ForestDarkColors.background,
                     forestColorsFor(resolveForestAppearance(ForestAppearance.System, blackInAuto = false, systemDark = true)).background)
        assertEquals(ForestLightColors.background,
                     forestColorsFor(resolveForestAppearance(ForestAppearance.System, blackInAuto = false, systemDark = false)).background)
    }
}
