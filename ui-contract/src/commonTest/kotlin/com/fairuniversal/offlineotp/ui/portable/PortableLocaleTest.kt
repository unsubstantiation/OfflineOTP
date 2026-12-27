package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PortableLocaleTest {
    @Test fun normalizesRegionCodesWithoutConfusingThemWithAndroidQualifiers() {
        assertEquals("en-RU", PortableLocale.normalize("en-ru"))
        assertEquals("sr-RS", PortableLocale.normalize("sr-rs"))
        assertEquals("en-RW", PortableLocale.normalize("en-rw"))
        assertEquals("en-RU", PortableLocale.normalize("en-RU"))
        assertEquals("en-RU", PortableLocale.normalize("en-rRU"))
        assertEquals("en-419", PortableLocale.normalize("en-419"))
        assertEquals("pt-BR", PortableLocale.normalize("pt-rBR"))
        assertEquals("pt-BR", PortableLocale.normalize("pt_BR"))
        assertEquals("zh-CN", PortableLocale.normalize("zh-Hans"))
        assertEquals("zh-TW", PortableLocale.normalize("zh-Hant-TW"))
        assertEquals("id", PortableLocale.normalize("in"))
        assertEquals("he", PortableLocale.normalize("iw"))
    }

    @Test fun thePickerRowsAreTheLanguagesThisBuildSpeaks() {
        val tags = PortableLocale.CHOICES.map { it.tag }
        // The system row is first and is not a language; every other row is one the build carries.
        assertEquals(PortableLocale.SYSTEM, tags.first())
        assertEquals(tags.size, tags.toSet().size, "a language is offered twice")
        for (tag in listOf("en", "de", "th", "ko", "af")) assertTrue(tag in tags, "missing $tag")
        // Retired on 2026-12-27 with their resource directories (convergence plan C22).
        for (tag in listOf("ast", "ca", "eu", "gl", "sk")) assertFalse(tag in tags, "retired $tag")
        // The words the settings dialog shows are the same rows, and only those.
        val labels = SettingsFlowWording.labels(ChoiceSettingsKind.LANGUAGE, null)
        assertEquals(tags.toSet(), labels.keys)
        // And the stored vocabulary is the same list in the same order.
        assertEquals(tags, ChoiceSettingsKind.LANGUAGE.values)
    }
}
