package com.fairuniversal.offlineotp.ui.unlock

import com.fairuniversal.offlineotp.ui.portable.PortableLocale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The first-run language row: the same list and order as settings, and one row per stored value. */
class SharedLanguageChoiceTest {
    private val rows = SharedLanguageChoice.rows()

    @Test fun everyRowIsTheSettingsListWithTheSystemDefaultSpoken() {
        val strings = SharedLanguageChoiceStrings(systemDefault = "Systemstandard")
        val labeled = SharedLanguageChoice.rows(strings)
        // One list: the same tags, in the same order the settings dialog offers them.
        assertEquals(PortableLocale.CHOICES.map { it.tag }, labeled.map { it.tag })
        assertEquals(PortableLocale.CHOICES.size, labeled.size)
        assertEquals(PortableLocale.SYSTEM, labeled.first().tag)
        assertEquals("Systemstandard", labeled.first().label)
        // Every language keeps its own name: a row must be recognisable in a language it is not in.
        assertEquals("Deutsch", labeled.first { it.tag == "de" }.label)
        assertEquals("日本語", labeled.first { it.tag == "ja" }.label)
        // One row per language plus the system row: the roster lives in `PortableLocale`.
        assertEquals(PortableLocale.CHOICES.size - 1, labeled.count { it.tag != PortableLocale.SYSTEM })
        // The roster this change added (convergence plan C22) is offered here too.
        for (tag in listOf("th", "ko", "af")) assertTrue(labeled.any { it.tag == tag }, "missing $tag")
    }

    @Test fun theStoredValueSelectsItsOwnRow() {
        assertEquals(0, SharedLanguageChoice.indexOf(null, rows))
        assertEquals(0, SharedLanguageChoice.indexOf("", rows))
        assertEquals(0, SharedLanguageChoice.indexOf("system", rows))
        assertEquals(0, SharedLanguageChoice.indexOf(" SYSTEM ", rows))
        for (choice in PortableLocale.CHOICES) {
            val index = SharedLanguageChoice.indexOf(choice.tag, rows)
            assertEquals(choice.tag, rows[index].tag, "round trip for ${choice.tag}")
        }
        assertTrue(SharedLanguageChoice.indexOf("de", rows) > 0)
    }

    @Test fun legacyAndBcpTagsAreOneRow() {
        // The picker writes `pt_BR`/`zh_CN`/`in`/`iw`; a hand-edited or imported store may hold the
        // BCP-47 spelling instead. Both must land on the row whose stored value is the legacy tag.
        for ((legacy, bcp) in listOf("pt_BR" to "pt-BR", "zh_CN" to "zh-CN", "zh_TW" to "zh-TW",
                "in" to "id", "iw" to "he")) {
            assertEquals(SharedLanguageChoice.indexOf(legacy, rows), SharedLanguageChoice.indexOf(bcp, rows),
                "$legacy vs $bcp")
            assertEquals(legacy, rows[SharedLanguageChoice.indexOf(bcp, rows)].tag)
        }
    }

    @Test fun anUnknownValueShowsTheSystemRow() {
        assertEquals(0, SharedLanguageChoice.indexOf("zz", rows))
        assertEquals(rows.first().label, SharedLanguageChoice.labelOf("zz", rows))
        assertEquals("", SharedLanguageChoice.labelOf(null, emptyList()))
    }

    @Test fun theRowIsSpokenInTheHostsLanguage() {
        // Nothing published: the English defaults, so a preview or a test renders.
        assertEquals("Language", SharedLanguageChoiceWording.of(null).label)
        assertEquals("System default", SharedLanguageChoiceWording.of(null).systemDefault)
        // The row's label is translated; the language names in it never are.
        val german = SharedLanguageChoiceWording.of("de")
        assertEquals("Sprache", german.label)
        assertEquals("Systemstandard", german.systemDefault)
        val rowsInGerman = SharedLanguageChoice.rows(german)
        assertEquals("Systemstandard", SharedLanguageChoice.labelOf("system", rowsInGerman))
        assertEquals("Deutsch", SharedLanguageChoice.labelOf("de", rowsInGerman))
        // A locale the catalogue does not carry falls back to the English defaults, not to nothing.
        assertEquals(SharedLanguageChoiceStrings(), SharedLanguageChoiceWording.of("zz"))
    }
}
