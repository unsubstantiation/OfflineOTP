package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.unlock.UnlockStrings
import com.fairuniversal.offlineotp.ui.unlock.UnlockWordingResolver
import kotlin.test.Test
import kotlin.test.assertEquals

class PortableLocaleWordingTest {
    @Test fun screenAndUnlockResolveKnownTranslationsAndFallback() {
        val screen = PortableVaultScreenWording.of("de-DE")
        assertEquals("Neues Konto hinzufügen", screen.add)
        assertEquals("Einstellungen", screen.settings)
        assertEquals(PortableVaultScreenStrings().clearDescription, screen.clearDescription)
        assertEquals(PortableVaultScreenStrings().add, PortableVaultScreenWording.of("zz").add)
        assertEquals(PortableVaultScreenStrings().settings, PortableVaultScreenWording.of("zz").settings)
        assertEquals("Entsperren", UnlockWordingResolver.of("de-DE").unlockAction)
        // The heading and its line resolve from the phone's auth resources too (chunk C8).
        assertEquals("Authentifizieren", UnlockWordingResolver.of("de-DE").title)
        assertEquals("Bitte authentifizieren Sie sich, um OfflineOTP zu starten!",
            UnlockWordingResolver.of("de-DE").message)
        assertEquals(UnlockStrings(), UnlockWordingResolver.of("zz"))
    }
}
