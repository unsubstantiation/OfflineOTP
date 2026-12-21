package com.fairuniversal.offlineotp.desktop.compose

import com.fairuniversal.offlineotp.ui.portable.ComposeLocales
import com.fairuniversal.offlineotp.ui.portable.PortableLocale
import com.fairuniversal.offlineotp.ui.portable.VaultControllerStrings
import com.fairuniversal.offlineotp.ui.portable.VaultWordingResolver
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

    @Test fun copyAndButtonWordingTracksLanguageChangesAndFallback() {
        val original = DesktopStrings.localeOverride
        try {
            DesktopStrings.applyLanguageChoice("en")
            assertEquals(VaultControllerStrings().copiedToClipboard, DesktopStrings.controller.copiedToClipboard)
            assertEquals("Cancel", DesktopStrings.cancel)
            assertEquals("Save", DesktopStrings.save)

            DesktopStrings.applyLanguageChoice("de")
            assertEquals(ComposeLocales.of("de", "toast_copied_to_clipboard"), DesktopStrings.controller.copiedToClipboard)
            assertEquals("Abbrechen", DesktopStrings.cancel)
            assertEquals("Speichern", DesktopStrings.save)
            assertEquals("Speichern", DesktopStrings.controller.actionSave)

            DesktopStrings.applyLanguageChoice("en")
            assertEquals(VaultControllerStrings().copiedToClipboard, DesktopStrings.controller.copiedToClipboard)
            assertEquals("Cancel", DesktopStrings.cancel)
            assertEquals("Save", DesktopStrings.save)
        } finally {
            DesktopStrings.localeOverride = original
        }
    }

    @Test fun systemChoiceResumesFollowingTheJvmLocale() {
        val originalOverride = DesktopStrings.localeOverride
        val originalSystemLocale = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.GERMANY)
            DesktopStrings.applyLanguageChoice("en")
            assertEquals("Cancel", DesktopStrings.cancel)
            DesktopStrings.applyLanguageChoice("system")
            assertEquals("Abbrechen", DesktopStrings.cancel)
            assertEquals(ComposeLocales.of("de-DE", "toast_copied_to_clipboard"), DesktopStrings.controller.copiedToClipboard)
            DesktopStrings.applyLanguageChoice(" SYSTEM ")
            assertEquals(null, DesktopStrings.localeOverride)
            assertEquals("Abbrechen", DesktopStrings.cancel)
        } finally {
            java.util.Locale.setDefault(originalSystemLocale)
            DesktopStrings.localeOverride = originalOverride
        }
    }

    @Test fun languageChoicesAndControllerWordsUseThePortableResolvers() {
        val original = DesktopStrings.localeOverride
        try {
            val choices = PortableLocale.CHOICES.map { it.tag }.filter { it != PortableLocale.SYSTEM } +
                listOf("pt-rBR", "zh-TW", "unknown")
            for (choice in choices) {
                DesktopStrings.applyLanguageChoice(choice)
                val locale = PortableLocale.normalize(choice)
                val expected = VaultWordingResolver.of(locale).controller
                assertEquals(locale, DesktopStrings.localeOverride)
                assertEquals(expected.copiedToClipboard, DesktopStrings.controller.copiedToClipboard)
                assertEquals(expected.actionSave, DesktopStrings.controller.actionSave)
                assertEquals(expected.vaultLocked, DesktopStrings.controller.vaultLocked)
            }
            DesktopStrings.applyLanguageChoice("pt-rBR")
            assertEquals("Cancelar", DesktopStrings.cancel)
        } finally {
            DesktopStrings.localeOverride = original
        }
    }

    @Test fun translatedVaultFieldsAndEnglishFallbackComeFromSharedResolver() {
        val german = DesktopStrings.vaultFor("de")
        assertEquals("Token kopieren", german.copyAction)
        assertEquals("Zähler", german.counterLabel)
        assertEquals(SharedVaultStrings.of("de").searchHint, german.searchHint)
        assertEquals(SharedVaultStrings.of(null).copyAction, DesktopStrings.vaultFor("missing").copyAction)
    }
}
