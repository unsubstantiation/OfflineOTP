package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Behavioral coverage for the generated catalogue's lookup, independent of host bridges. */
class ComposeLocalesTest {
    @Test fun resolvesRegionalAndLegacyTags() {
        assertEquals("Abbrechen", ComposeLocales.of("de", "compose_cancel"))
        assertEquals("Abbrechen", ComposeLocales.of("de-AT", "compose_cancel"))
        assertEquals("Cancelar", ComposeLocales.of("pt_BR", "compose_cancel"))
        assertEquals("Cancelar", ComposeLocales.of("pt-rBR", "compose_cancel"))
        assertEquals("Batal", ComposeLocales.of("in", "compose_cancel"))
        assertEquals("בטל", ComposeLocales.of("iw", "compose_cancel"))
    }

    @Test fun chineseScriptsResolveToTheirRegionalCatalogues() {
        assertEquals(ComposeLocales.of("zh-CN", "label_issuer"), ComposeLocales.of("zh-Hans", "label_issuer"))
        assertEquals(ComposeLocales.of("zh-TW", "label_issuer"), ComposeLocales.of("zh-Hant", "label_issuer"))
        assertEquals("签发方", ComposeLocales.of("zh-CN", "label_issuer"))
        assertEquals("發行者", ComposeLocales.of("zh-TW", "label_issuer"))
    }

    @Test fun missingValuesReturnNullForTheHostToApplyItsEnglishDefault() {
        assertNull(ComposeLocales.of(null, "compose_cancel"))
        assertNull(ComposeLocales.of("system", "compose_cancel"))
        assertNull(ComposeLocales.of("zz-ZZ", "compose_cancel"))
        assertNull(ComposeLocales.of("de", "not_a_real_key"))
        // A regional catalogue without a generic language must not borrow an unrelated region.
        assertNull(ComposeLocales.of("pt-PT", "compose_cancel"))
    }

    @Test fun androidEscapesReachOtherHostsAsThePhoneShowsThem() {
        assertEquals("Cacher l'émetteur", ComposeLocales.of("fr", "settings_title_hide_issuer"))
        assertEquals("%d\"", ComposeLocales.of("el", "format_custom_period"))
    }

    @Test fun settingsWordsThePhoneTranslatesAreCarried() {
        val word = ComposeLocales.of("de", "settings_title_card_layout")
        assertEquals(word, PortablePageChrome.of("de").cardLayout)
        assertTrue(word != null && word != PortablePageChrome.of("en").cardLayout)
    }

    @Test fun effectiveLocaleUsesTheSystemOnlyWhenRequestedOrUnset() {
        assertEquals("de-AT", PortableLocale.effective("system", "de-AT"))
        assertEquals("de-AT", PortableLocale.effective(null, "de-AT"))
        assertEquals("pt-BR", PortableLocale.effective("pt_BR", "de-AT"))
    }

    @Test fun cardCommandDescriptionsResolveThroughTheCatalogueWithEnglishFallback() {
        // No locale carries the description keys yet (chunk C6 added them to the base catalogue),
        // so a German face must still speak the catalogue's English — the shared phrasing, with
        // the entry's name inside it, on every host.
        val card = VaultWordingResolver.of("de").surface.card
        assertEquals("Show or hide the code for Acme", card.revealDescription("Acme"))
        assertEquals("Move Acme up", card.moveUp("Acme"))
        assertEquals("Move Acme down", card.moveDown("Acme"))
        assertEquals("Copy for Acme", card.commandDescription("Copy", "Acme"))
    }

    @Test fun duplicateIssuerQuestionReusesThePhonesDialogWords() {
        // The keys already exist on the phone (`dialog_*_duplicate_issuer`, `button_add_anyway`);
        // until a locale translates them the resolved face is the phone's English, word for word.
        val controller = VaultWordingResolver.of("de").controller
        assertEquals("Issuer already exists", controller.duplicateIssuerTitle)
        assertEquals(
            "An account for Acme is already in your vault. Add another account from this issuer anyway?",
            controller.duplicateIssuerMessage("Acme"))
        assertEquals("Add anyway", controller.duplicateIssuerAddAnyway)
        assertEquals("Issuer already exists", VaultControllerStrings().duplicateIssuerTitle)
    }
}
