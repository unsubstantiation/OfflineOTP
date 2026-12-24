package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals

class PortableAppearanceTest {
    @Test fun storedValueIsNormalizedOnceForEveryHost() {
        assertEquals(PortableAppearance.LIGHT, PortableAppearance.value("light"))
        assertEquals(PortableAppearance.DARK, PortableAppearance.value(" Dark "))
        assertEquals(PortableAppearance.BLACK, PortableAppearance.value("BLACK"))
        assertEquals(PortableAppearance.SYSTEM, PortableAppearance.value("system"))
        // Never chosen is a concrete theme, not "follows the OS".
        assertEquals(PortableAppearance.DARK, PortableAppearance.value(null))
        assertEquals(PortableAppearance.DARK, PortableAppearance.value(""))
        assertEquals(PortableAppearance.DARK, PortableAppearance.value("purple"))
    }

    @Test fun theVocabularyIsTheOsValueAndTheThreeThemes() {
        assertEquals(listOf("light", "dark", "black"), PortableAppearance.themes)
        assertEquals(listOf("system", "light", "dark", "black"), PortableAppearance.values)
    }

    @Test fun thePageDrawsTheSameRowsForTheSameFacts() {
        val words = mutableSetOf<SettingsOverviewWord>()
        val groups = SettingsOverviewProjection.groups(
            SettingsOverviewSnapshot("Never", 0, "STANDARD", "", appearanceValue = PortableAppearance.SYSTEM),
            "en"
        ) { words.add(it); "word:" + it.name }
        // The page asks for every word once; every row is drawn on every build.
        assertEquals(SettingsOverviewWord.entries.toSet(), words)
        val keys = groups.flatMap { it.items }.map { it.key }
        val page = VaultPageBody.SETTINGS
        assertEquals(page.rows().map { it.key }, keys)
        assertEquals("word:AUTO_LOCK", groups.flatMap { it.items }.first { it.key == "autoLock" }.label)
    }
}
