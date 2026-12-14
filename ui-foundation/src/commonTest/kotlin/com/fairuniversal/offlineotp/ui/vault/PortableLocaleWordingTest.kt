package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.unlock.UnlockStrings
import com.fairuniversal.offlineotp.ui.unlock.UnlockWordingResolver
import kotlin.test.Test
import kotlin.test.assertEquals

class PortableLocaleWordingTest {
    @Test fun screenAndUnlockResolveKnownTranslationsAndFallback() {
        val screen = PortableVaultScreenWording.of("de-DE")
        assertEquals("Sortieren", screen.sort)
        assertEquals("Einstellungen", screen.settings)
        assertEquals(PortableVaultScreenStrings().clearDescription, screen.clearDescription)
        assertEquals(PortableVaultScreenStrings().sort, PortableVaultScreenWording.of("zz").sort)
        assertEquals(PortableVaultScreenStrings().settings, PortableVaultScreenWording.of("zz").settings)
        assertEquals("Entsperren", UnlockWordingResolver.of("de-DE").unlockAction)
        assertEquals(UnlockStrings(), UnlockWordingResolver.of("zz"))
    }
}
