package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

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
        assertEquals("Spezielle Funktionen aktivieren", ComposeLocales.of("de", "settings_title_special_features"))
        assertEquals("Spezielle Funktionen aktivieren", PortablePageChrome.of("de").specialFeatures)
    }

    @Test fun effectiveLocaleUsesTheSystemOnlyWhenRequestedOrUnset() {
        assertEquals("de-AT", PortableLocale.effective("system", "de-AT"))
        assertEquals("de-AT", PortableLocale.effective(null, "de-AT"))
        assertEquals("pt-BR", PortableLocale.effective("pt_BR", "de-AT"))
    }
}
