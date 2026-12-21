package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.Test
import kotlin.test.assertEquals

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
}
