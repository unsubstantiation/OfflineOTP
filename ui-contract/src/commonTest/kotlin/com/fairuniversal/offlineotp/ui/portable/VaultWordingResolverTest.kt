package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class VaultWordingResolverTest {
    @Test fun localeResolvesAvailableWordsAndKeepsEnglishFallbacks() {
        val german = VaultWordingResolver.of("de-DE")
        assertEquals("Speichern", german.surface.operations.save)
        assertEquals("Abbrechen", german.surface.operations.cancel)
        assertEquals("Zähler", german.surface.card.counter)
        assertEquals("Token kopieren", german.surface.card.commandWord(VaultCardCommandWord.COPY_TOKEN))
        // No German face for privacy_reveal: the fallback is the shared catalogue's English
        // default, the same sentence the JVM hosts show (DV-03).
        assertEquals("Reveal entry details", german.surface.card.commandWord(VaultCardCommandWord.PRIVACY_REVEAL))
        assertEquals("Einstellungen", german.surface.settings.title)
        assertEquals(VaultHostWording.surface.operations.unsupportedAction, german.surface.operations.unsupportedAction)
        val unknown = VaultWordingResolver.of("zz")
        assertEquals(VaultHostWording.surface.operations.save, unknown.surface.operations.save)
        assertEquals(VaultHostWording.surface.card.counter, unknown.surface.card.counter)
    }

    @Test fun assignmentReusesOneFaceAcrossControllersAndSurfaces() {
        val words = VaultWordingResolver.of("de")
        val controller = words.assignController(PortableVaultController())
        assertSame(words.controller, controller.strings)
        assertSame(words.surface, controller.surfaceStrings)
        assertSame(words.surface.preferences, words.assignPreferences(VaultPreferenceSurfaces()).strings)
        assertSame(words.surface.operations, words.assignOperations(VaultOperationSurfaces()).strings)
        assertSame(words.surface.settings, words.assignSettings(VaultSettingsSurfaces()).strings)
    }

    @Test fun portableCardActionLabelsUseResolvedWordingNotCommandIds() {
        val words = VaultWordingResolver.of("de").surface.card
        val card = PortableCard(0, "issuer", "account", "account", "123456", "", "TOTP", 15,
            true, false, true, "issuer")
        val content = portableCardContent(card, PortableVaultState.EMPTY, PortableCardLayout.DEFAULT, words)
        assertEquals("Token kopieren", content.actions.single { it.key == PortableCardCommands.COPY }.label)
        assertEquals("Bearbeiten", content.actions.single { it.key == PortableCardCommands.EDIT }.label)
    }
    @Test fun independentCardWordsNeverDependOnTheLastControllerAssigned() {
        val first = PortableCardStrings(counter = "First", pinRequired = "PIN one", noCode = "No one")
        val second = PortableCardStrings(counter = "Second", pinRequired = "PIN two", noCode = "No two")
        val card = PortableCard(0, "issuer", "account", "account", "123456", "", "HOTP", 0,
            true, true, true, "issuer", counterLabel = "42", isOtp = true)
        val one = portableCardContent(card, PortableVaultState.EMPTY, PortableCardLayout.DEFAULT, first)
        VaultWordingResolver.of("de").assignController(PortableVaultController())
        val two = portableCardContent(card, PortableVaultState.EMPTY, PortableCardLayout.DEFAULT, second)
        val oneAgain = portableCardContent(card, PortableVaultState.EMPTY, PortableCardLayout.DEFAULT, first)
        assertEquals("First 42", one.counterText)
        assertEquals("Second 42", two.counterText)
        assertEquals(one.counterText, oneAgain.counterText)
        assertEquals("PIN one", one.pinRequiredLabel)
        assertEquals("No one", one.noCodeLabel)
        assertEquals("PIN two", two.pinRequiredLabel)
        assertEquals("No two", two.noCodeLabel)
        assertEquals("first archive 5", PortableCardDetail.archiveContentWithStrings(5, first.copy(archive = { "first archive $it" })))
        assertEquals("first 3", PortableCodeFormat.remainingDescriptionWithStrings(3, first.copy(secondsLeft = { "first $it" })))
    }

}
