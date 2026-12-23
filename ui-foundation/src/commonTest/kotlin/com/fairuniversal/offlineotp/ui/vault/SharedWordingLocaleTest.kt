package com.fairuniversal.offlineotp.ui.vault

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A shared dialog given no words answers in the language its host published. */
class SharedWordingLocaleTest {
    private fun published(check: () -> Unit) = try { check() } finally { SharedWordingLocale.publish(null) }

    @Test fun thePublishedLanguageReachesTheDefault() = published {
        assertEquals("Theme", AppearanceWording.of().title)
        SharedWordingLocale.publish("de-DE")
        assertEquals("Design", AppearanceWording.of().title)
        assertEquals("Helles Design", AppearanceWording.of().light)
        // The language the host published last wins, as when a choice is saved in settings.
        SharedWordingLocale.publish("en")
        assertEquals("Theme", AppearanceWording.of().title)
    }

    @Test fun aCountIsFilledInWhetherOrNotTheSentenceIsTranslated() = published {
        for (tag in listOf(null, "de", "ja", "pt-BR")) {
            SharedWordingLocale.publish(tag)
            val question = ThunderbirdImportWording.of().question(7)
            assertTrue("7" in question && "%" !in question, "$tag: $question")
        }
    }

    @Test fun noTranslatedWelcomeShowsMarkup() {
        for (tag in com.fairuniversal.offlineotp.ui.portable.ComposeLocales.LANGUAGES) {
            val words = com.fairuniversal.offlineotp.ui.unlock.SharedSetupWizardWording.of(tag)
            assertTrue("<" !in words.welcomeDescription + words.passwordDescription + words.doneMessage, tag)
        }
    }
}
