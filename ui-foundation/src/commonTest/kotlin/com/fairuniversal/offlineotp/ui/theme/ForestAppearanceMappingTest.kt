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
}
